import { randomUUID } from 'expo-crypto';
import { Directory, File, Paths } from 'expo-file-system';

const SCREENSHOTS_DIR_NAME = 'screenshots';

function getScreenshotsDir(): Directory {
  return new Directory(Paths.document, SCREENSHOTS_DIR_NAME);
}

function ensureScreenshotsDir(): Directory {
  const dir = getScreenshotsDir();
  if (!dir.exists) {
    dir.create({ intermediates: true, idempotent: true });
  }
  return dir;
}

function extractExtension(sourceUri: string): string {
  const withoutQuery = sourceUri.split('?')[0]?.split('#')[0] ?? '';
  const match = withoutQuery.match(/\.([a-zA-Z0-9]{2,5})$/);
  if (!match) {
    return 'jpg';
  }
  const ext = match[1].toLowerCase();
  if (ext === 'jpeg' || ext === 'jpg' || ext === 'png' || ext === 'webp' || ext === 'heic') {
    return ext;
  }
  return 'jpg';
}

/**
 * Copies an image from a picker, share intent, or media library URI into
 * app-private storage (`Paths.document/screenshots/<uuid>.<ext>`).
 * Never moves or mutates the original file.
 */
export async function importImage(sourceUri: string): Promise<string> {
  const dir = ensureScreenshotsDir();
  const ext = extractExtension(sourceUri);
  const filename = `${randomUUID()}.${ext}`;
  const destination = new File(dir, filename);
  const source = new File(sourceUri);
  await source.copy(destination);
  return destination.uri;
}

/**
 * Deletes a locally stored screenshot file only if it lives inside the app's
 * `screenshots/` directory. Silently ignores missing files.
 */
export function deleteLocalImage(uri: string): void {
  try {
    const dir = getScreenshotsDir();
    const normalizedDir = dir.uri.endsWith('/') ? dir.uri : `${dir.uri}/`;
    if (!uri.startsWith(normalizedDir)) {
      return;
    }
    const file = new File(uri);
    if (file.exists) {
      file.delete();
    }
  } catch (err) {
    console.warn('Failed to delete local screenshot image:', err);
  }
}
