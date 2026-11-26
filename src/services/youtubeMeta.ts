import { updateTitle } from '../db/itemsRepo';

const OEMBED_TIMEOUT_MS = 4_000;

interface OEmbedResponse {
  title?: unknown;
}

/**
 * Fire-and-forget enrichment of a saved YouTube item's title via YouTube's
 * unauthenticated oEmbed endpoint. Never blocks saving and silently ignores errors.
 */
export function enrichYouTubeTitle(
  itemId: string,
  youtubeUrl: string,
  onUpdated: () => void
): void {
  void (async () => {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), OEMBED_TIMEOUT_MS);

    try {
      const endpoint = `https://www.youtube.com/oembed?url=${encodeURIComponent(youtubeUrl)}&format=json`;
      const response = await fetch(endpoint, { signal: controller.signal });
      if (!response.ok) {
        return;
      }
      const data = (await response.json()) as OEmbedResponse;
      if (typeof data.title === 'string') {
        const trimmed = data.title.trim();
        if (trimmed.length > 0) {
          await updateTitle(itemId, trimmed);
          onUpdated();
        }
      }
    } catch {
      // Offline or unavailable: keep placeholder title quietly.
    } finally {
      clearTimeout(timer);
    }
  })();
}
