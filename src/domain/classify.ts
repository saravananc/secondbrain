import type { ItemType } from './types';
import {
  extractFirstUrl,
  getHostname,
  normalizeInstagram,
  normalizeYouTube,
} from './urls';

export interface ClassifyInput {
  text?: string;
  imageUri?: string;
  mimeType?: string;
  isManual?: boolean;
  now?: Date;
}

export interface ClassifyResult {
  type: ItemType;
  tag: string;
  title: string;
  content: string;
  sourceRef: string | null;
}

function extractCaption(fullText: string, matchedUrl: string): string {
  const withoutUrl = fullText
    .replace(matchedUrl, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .replace(/^[-–—:|]+\s*/, '')
    .replace(/\s*[-–—:|]+$/, '')
    .trim();
  return withoutUrl;
}

function truncate(text: string, maxLen: number): string {
  if (text.length <= maxLen) {
    return text;
  }
  return text.slice(0, maxLen).trimEnd();
}

function formatScreenshotTimestamp(date: Date): string {
  try {
    return date.toLocaleString(undefined, {
      month: 'short',
      day: 'numeric',
      hour: 'numeric',
      minute: '2-digit',
    });
  } catch {
    return date.toISOString().slice(0, 16).replace('T', ' ');
  }
}

/**
 * Classifies shared or manually entered text, URLs, or images into a Second Brain item shape.
 */
export function classify(input: ClassifyInput): ClassifyResult {
  if (input.imageUri) {
    const timestamp = formatScreenshotTimestamp(input.now ?? new Date());
    return {
      type: 'screenshot',
      tag: 'Screenshot',
      title: `Screenshot · ${timestamp}`,
      content: input.imageUri,
      sourceRef: null,
    };
  }

  const rawText = (input.text ?? '').trim();
  const firstUrl = extractFirstUrl(rawText);

  if (firstUrl) {
    const youtubeUrl = normalizeYouTube(firstUrl);
    if (youtubeUrl) {
      const caption = extractCaption(rawText, firstUrl);
      const fallbackTitle = youtubeUrl.includes('/shorts/')
        ? 'YouTube Short'
        : 'YouTube video';
      return {
        type: 'youtube',
        tag: 'YouTube',
        title: caption ? truncate(caption, 80) : fallbackTitle,
        content: youtubeUrl,
        sourceRef: youtubeUrl,
      };
    }

    const instagramUrl = normalizeInstagram(firstUrl);
    if (instagramUrl) {
      const caption = extractCaption(rawText, firstUrl);
      return {
        type: 'reel',
        tag: 'Reels',
        title: caption ? truncate(caption, 80) : 'Instagram Reel',
        content: instagramUrl,
        sourceRef: instagramUrl,
      };
    }

    const host = getHostname(firstUrl);
    return {
      type: 'note',
      tag: 'Shared',
      title: host ?? 'Shared link',
      content: rawText,
      sourceRef: null,
    };
  }

  const firstLine =
    rawText
      .split(/\r?\n/)
      .map((line) => line.trim())
      .find((line) => line.length > 0) ?? 'Untitled note';

  return {
    type: 'note',
    tag: input.isManual ? 'Note' : 'Shared',
    title: truncate(firstLine, 80),
    content: rawText,
    sourceRef: null,
  };
}
