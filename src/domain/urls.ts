const TRACKING_PARAMS = new Set([
  'si',
  'igsh',
  'igshid',
  'feature',
  'fbclid',
  'pp',
]);

const YOUTUBE_HOSTS = new Set([
  'youtube.com',
  'www.youtube.com',
  'm.youtube.com',
  'music.youtube.com',
  'youtu.be',
  'www.youtu.be',
]);

const INSTAGRAM_HOSTS = new Set([
  'instagram.com',
  'www.instagram.com',
  'm.instagram.com',
]);

/**
 * Extracts the first http(s) URL from text, trimming trailing punctuation
 * commonly attached when sharing captions from social apps.
 */
export function extractFirstUrl(text: string): string | null {
  const match = text.match(/https?:\/\/\S+/i);
  if (!match) {
    return null;
  }
  const trimmed = match[0].replace(/[),.;:!?'">\]]+$/g, '');
  return trimmed.length > 0 ? trimmed : null;
}

/**
 * Removes common tracking query parameters (utm_*, si, igsh, igshid, feature, fbclid, pp).
 */
export function stripTracking(rawUrl: string): string {
  try {
    const parsed = new URL(rawUrl.trim());
    const keysToDelete: string[] = [];
    parsed.searchParams.forEach((_, key) => {
      const lower = key.toLowerCase();
      if (lower.startsWith('utm_') || TRACKING_PARAMS.has(lower)) {
        keysToDelete.push(key);
      }
    });
    for (const key of keysToDelete) {
      parsed.searchParams.delete(key);
    }
    return parsed.toString();
  } catch {
    return rawUrl.trim();
  }
}

/**
 * Detects and normalizes YouTube URLs across watch, shorts, live, embed, and youtu.be forms.
 * Preserves Shorts path and optional `t` timestamp parameter.
 */
export function normalizeYouTube(rawUrl: string): string | null {
  try {
    const cleaned = stripTracking(rawUrl);
    const parsed = new URL(cleaned);
    const host = parsed.hostname.toLowerCase();
    if (!YOUTUBE_HOSTS.has(host)) {
      return null;
    }

    const segments = parsed.pathname.split('/').filter(Boolean);
    let videoId: string | null = null;
    let isShort = false;

    if (host === 'youtu.be' || host === 'www.youtu.be') {
      videoId = segments[0] ?? null;
    } else if (segments[0] === 'watch') {
      videoId = parsed.searchParams.get('v');
    } else if (segments[0] === 'shorts' && segments[1]) {
      videoId = segments[1];
      isShort = true;
    } else if ((segments[0] === 'live' || segments[0] === 'embed') && segments[1]) {
      videoId = segments[1];
    }

    if (!videoId || !/^[A-Za-z0-9_-]{3,}$/.test(videoId)) {
      return null;
    }

    const timestamp = parsed.searchParams.get('t');
    if (isShort) {
      const base = `https://www.youtube.com/shorts/${videoId}`;
      return timestamp ? `${base}?t=${encodeURIComponent(timestamp)}` : base;
    }

    const base = `https://www.youtube.com/watch?v=${encodeURIComponent(videoId)}`;
    return timestamp ? `${base}&t=${encodeURIComponent(timestamp)}` : base;
  } catch {
    return null;
  }
}

/**
 * Detects and normalizes Instagram Reel, Post, and IGTV URLs.
 */
export function normalizeInstagram(rawUrl: string): string | null {
  try {
    const cleaned = stripTracking(rawUrl);
    const parsed = new URL(cleaned);
    const host = parsed.hostname.toLowerCase();
    if (!INSTAGRAM_HOSTS.has(host)) {
      return null;
    }

    const segments = parsed.pathname.split('/').filter(Boolean);
    if (segments.length < 2) {
      return null;
    }

    const kind = segments[0].toLowerCase();
    const code = segments[1];
    if (!code || !/^[A-Za-z0-9_-]+$/.test(code)) {
      return null;
    }

    if (kind === 'reel' || kind === 'reels' || kind === 'tv') {
      return `https://www.instagram.com/reel/${code}/`;
    }
    if (kind === 'p') {
      return `https://www.instagram.com/p/${code}/`;
    }
    return null;
  } catch {
    return null;
  }
}

export function getHostname(rawUrl: string): string | null {
  try {
    const parsed = new URL(rawUrl);
    return parsed.hostname.replace(/^www\./i, '').toLowerCase() || null;
  } catch {
    return null;
  }
}
