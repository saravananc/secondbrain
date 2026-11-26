import * as MediaLibrary from 'expo-media-library';
import { Platform } from 'react-native';

import { addItem, hasSourceRef } from '../db/itemsRepo';
import {
  getLastScreenshotSyncAt,
  isAutoScreenshotEnabled,
  setAutoScreenshotEnabled,
  setLastScreenshotSyncAt,
} from '../db/settingsRepo';
import { classify } from '../domain/classify';
import { importImage } from './mediaStore';

// Platform reality:
// Neither iOS nor Android allows a killed/terminated app to silently watch the
// user's photo library in the background. Second Brain syncs screenshots when the
// app launches (DB ready), when it returns to the foreground (AppState -> 'active'),
// on manual pull-to-refresh / Settings "Sync now", and via MediaLibrary.addListener
// while the app is active.

const MAX_ASSETS_PER_RUN = 200;
const PAGE_SIZE = 50;
const CLOCK_SKEW_OVERLAP_MS = 60_000;
const LISTENER_DEBOUNCE_MS = 1_500;

let syncMutex = false;

export interface ScreenshotSyncResult {
  added: number;
  isFirstBaseline: boolean;
  skippedNoPermission?: boolean;
}

export async function getPhotoPermissionStatus(): Promise<MediaLibrary.PermissionResponse> {
  return MediaLibrary.getPermissionsAsync(false, ['photo']);
}

export async function requestPhotoPermissions(): Promise<MediaLibrary.PermissionResponse> {
  const response = await MediaLibrary.requestPermissionsAsync(false, ['photo']);
  if (!response.granted) {
    await setAutoScreenshotEnabled(false);
  }
  return response;
}

function normalizeTimestampMs(raw: number | null | undefined): number {
  if (typeof raw !== 'number' || !Number.isFinite(raw) || raw <= 0) {
    return Date.now();
  }
  return raw > 1e12 ? raw : raw * 1000;
}

interface CandidateAsset {
  asset: MediaLibrary.Asset;
  creationTimeMs: number;
}

async function fetchScreenshotCandidates(sinceMs: number): Promise<CandidateAsset[]> {
  const candidates: CandidateAsset[] = [];
  const seenIds = new Set<string>();

  if (Platform.OS === 'ios') {
    const smartAlbums = await MediaLibrary.Album.getSmartAlbums();
    let screenshotsAlbum: MediaLibrary.Album | null = null;
    for (const album of smartAlbums) {
      const title = await album.getTitle();
      if (/^screenshots$/i.test(title) || /screenshot/i.test(title)) {
        screenshotsAlbum = album;
        break;
      }
    }

    let offset = 0;
    while (candidates.length < MAX_ASSETS_PER_RUN) {
      const query = new MediaLibrary.Query()
        .eq(MediaLibrary.AssetField.MEDIA_TYPE, MediaLibrary.MediaType.IMAGE)
        .gte(MediaLibrary.AssetField.CREATION_TIME, sinceMs)
        .orderBy({ key: MediaLibrary.AssetField.CREATION_TIME, ascending: false })
        .limit(PAGE_SIZE)
        .offset(offset);

      if (screenshotsAlbum) {
        query.album(screenshotsAlbum);
      } else {
        query.contains(
          MediaLibrary.AssetField.MEDIA_SUBTYPES,
          MediaLibrary.MediaSubtype.SCREENSHOT
        );
      }

      const metaList = await query.exeForMetadata();
      if (metaList.length === 0) {
        break;
      }

      for (const meta of metaList) {
        if (seenIds.has(meta.id)) {
          continue;
        }
        seenIds.add(meta.id);
        candidates.push({
          asset: new MediaLibrary.Asset(meta.id),
          creationTimeMs: normalizeTimestampMs(meta.creationTime),
        });
        if (candidates.length >= MAX_ASSETS_PER_RUN) {
          break;
        }
      }

      if (metaList.length < PAGE_SIZE) {
        break;
      }
      offset += PAGE_SIZE;
    }

    return candidates;
  }

  // Android: check albums whose title matches /screenshot/i first, then fallback to filename scan.
  const albumsMeta = await MediaLibrary.Album.getAlbumsMetadata();
  const screenshotAlbums = albumsMeta.filter((a) => /screenshot/i.test(a.title));

  if (screenshotAlbums.length > 0) {
    for (const albumMeta of screenshotAlbums) {
      const album = new MediaLibrary.Album(albumMeta.id);
      let offset = 0;
      while (candidates.length < MAX_ASSETS_PER_RUN) {
        const metaList = await new MediaLibrary.Query()
          .album(album)
          .eq(MediaLibrary.AssetField.MEDIA_TYPE, MediaLibrary.MediaType.IMAGE)
          .gte(MediaLibrary.AssetField.CREATION_TIME, sinceMs)
          .orderBy({ key: MediaLibrary.AssetField.CREATION_TIME, ascending: false })
          .limit(PAGE_SIZE)
          .offset(offset)
          .exeForMetadata();

        if (metaList.length === 0) {
          break;
        }

        for (const meta of metaList) {
          if (seenIds.has(meta.id)) {
            continue;
          }
          seenIds.add(meta.id);
          candidates.push({
            asset: new MediaLibrary.Asset(meta.id),
            creationTimeMs: normalizeTimestampMs(meta.creationTime),
          });
          if (candidates.length >= MAX_ASSETS_PER_RUN) {
            break;
          }
        }

        if (metaList.length < PAGE_SIZE) {
          break;
        }
        offset += PAGE_SIZE;
      }
    }
    return candidates;
  }

  // Fallback on Android devices where screenshots are placed in a non-standard folder
  let offset = 0;
  let scanned = 0;
  while (scanned < MAX_ASSETS_PER_RUN) {
    const metaList = await new MediaLibrary.Query()
      .eq(MediaLibrary.AssetField.MEDIA_TYPE, MediaLibrary.MediaType.IMAGE)
      .gte(MediaLibrary.AssetField.CREATION_TIME, sinceMs)
      .orderBy({ key: MediaLibrary.AssetField.CREATION_TIME, ascending: false })
      .limit(PAGE_SIZE)
      .offset(offset)
      .exeForMetadata();

    if (metaList.length === 0) {
      break;
    }
    scanned += metaList.length;

    for (const meta of metaList) {
      if (!meta.filename || !/screenshot/i.test(meta.filename)) {
        continue;
      }
      if (seenIds.has(meta.id)) {
        continue;
      }
      seenIds.add(meta.id);
      candidates.push({
        asset: new MediaLibrary.Asset(meta.id),
        creationTimeMs: normalizeTimestampMs(meta.creationTime),
      });
    }

    if (metaList.length < PAGE_SIZE) {
      break;
    }
    offset += PAGE_SIZE;
  }

  return candidates;
}

/**
 * Syncs newly taken screenshots into Second Brain when auto-sync is enabled and permitted.
 * On first run, records a baseline timestamp without importing historical screenshots.
 */
export async function syncScreenshots(bump: () => void): Promise<ScreenshotSyncResult> {
  if (syncMutex) {
    return { added: 0, isFirstBaseline: false };
  }

  syncMutex = true;
  try {
    const enabled = await isAutoScreenshotEnabled();
    if (!enabled) {
      return { added: 0, isFirstBaseline: false };
    }

    const permission = await getPhotoPermissionStatus();
    if (!permission.granted) {
      return { added: 0, isFirstBaseline: false, skippedNoPermission: true };
    }

    const lastSyncIso = await getLastScreenshotSyncAt();
    if (!lastSyncIso) {
      await setLastScreenshotSyncAt(new Date().toISOString());
      return { added: 0, isFirstBaseline: true };
    }

    const lastSyncMs = new Date(lastSyncIso).getTime();
    const sinceMs = Number.isFinite(lastSyncMs)
      ? Math.max(0, lastSyncMs - CLOCK_SKEW_OVERLAP_MS)
      : Date.now() - CLOCK_SKEW_OVERLAP_MS;

    const candidates = await fetchScreenshotCandidates(sinceMs);
    let added = 0;
    let newestProcessedMs = 0;

    for (const { asset, creationTimeMs } of candidates) {
      const exists = await hasSourceRef('auto_screenshot', asset.id);
      if (exists) {
        if (creationTimeMs > newestProcessedMs) {
          newestProcessedMs = creationTimeMs;
        }
        continue;
      }

      try {
        if (Platform.OS === 'ios') {
          const inCloud = await asset.getIsInCloud();
          if (inCloud) {
            // Best-effort getUri may download from iCloud; skip on failure and retry next sync.
          }
        }
        const sourceUri = await asset.getUri();
        if (!sourceUri) {
          continue;
        }

        const localUri = await importImage(sourceUri);
        const createdDate = new Date(creationTimeMs);
        const classified = classify({ imageUri: localUri, now: createdDate });

        const { duplicate } = await addItem({
          type: 'screenshot',
          title: classified.title,
          content: classified.content,
          tag: '',
          source: 'auto_screenshot',
          sourceRef: asset.id,
          createdAt: createdDate.toISOString(),
        });

        if (!duplicate) {
          added += 1;
        }
        if (creationTimeMs > newestProcessedMs) {
          newestProcessedMs = creationTimeMs;
        }
      } catch (err) {
        console.warn('Skipping screenshot asset during sync:', err);
      }
    }

    if (newestProcessedMs > 0) {
      await setLastScreenshotSyncAt(new Date(newestProcessedMs).toISOString());
    }

    if (added > 0) {
      bump();
    }

    return { added, isFirstBaseline: false };
  } catch (err) {
    console.warn('Screenshot sync error:', err);
    return { added: 0, isFirstBaseline: false };
  } finally {
    syncMutex = false;
  }
}

/**
 * Registers a debounced (1.5 s) MediaLibrary listener while the app is active.
 */
export function subscribeToScreenshotChanges(
  onSyncResult: (result: ScreenshotSyncResult) => void,
  bump: () => void
): () => void {
  let timer: ReturnType<typeof setTimeout> | null = null;
  const subscription = MediaLibrary.addListener(() => {
    if (timer) {
      clearTimeout(timer);
    }
    timer = setTimeout(() => {
      void syncScreenshots(bump).then(onSyncResult);
    }, LISTENER_DEBOUNCE_MS);
  });

  return () => {
    if (timer) {
      clearTimeout(timer);
      timer = null;
    }
    subscription.remove();
  };
}
