import {
  extractFirstUrl,
  getHostname,
  normalizeInstagram,
  normalizeYouTube,
  stripTracking,
} from '../src/domain/urls';

describe('urls domain helpers', () => {
  describe('extractFirstUrl', () => {
    it('extracts URL from caption text and trims trailing punctuation', () => {
      expect(
        extractFirstUrl('Check out this cool video: https://youtu.be/dQw4w9WgXcQ?si=abc).')
      ).toBe('https://youtu.be/dQw4w9WgXcQ?si=abc');

      expect(
        extractFirstUrl('Great thread (https://example.com/post?id=1), worth reading!')
      ).toBe('https://example.com/post?id=1');
    });

    it('returns null when no URL is present', () => {
      expect(extractFirstUrl('Buy milk and eggs tomorrow')).toBeNull();
      expect(extractFirstUrl('')).toBeNull();
    });
  });

  describe('stripTracking', () => {
    it('removes utm_*, si, igsh, igshid, feature, fbclid, and pp while keeping meaningful params', () => {
      const cleaned = stripTracking(
        'https://www.youtube.com/watch?v=abc123&si=track1&utm_source=share&utm_medium=ios&t=42&feature=shared&pp=ygUQ'
      );
      const parsed = new URL(cleaned);
      expect(parsed.searchParams.get('v')).toBe('abc123');
      expect(parsed.searchParams.get('t')).toBe('42');
      expect(parsed.searchParams.has('si')).toBe(false);
      expect(parsed.searchParams.has('utm_source')).toBe(false);
      expect(parsed.searchParams.has('feature')).toBe(false);
      expect(parsed.searchParams.has('pp')).toBe(false);
    });
  });

  describe('normalizeYouTube', () => {
    it('normalizes watch, youtu.be, m., music., live, and embed URLs to standard watch URL', () => {
      expect(
        normalizeYouTube('https://www.youtube.com/watch?v=OP3dA2GcAh8&si=xyz')
      ).toBe('https://www.youtube.com/watch?v=OP3dA2GcAh8');

      expect(normalizeYouTube('https://youtu.be/OP3dA2GcAh8?si=abc&t=90')).toBe(
        'https://www.youtube.com/watch?v=OP3dA2GcAh8&t=90'
      );

      expect(normalizeYouTube('https://m.youtube.com/watch?v=OP3dA2GcAh8')).toBe(
        'https://www.youtube.com/watch?v=OP3dA2GcAh8'
      );

      expect(
        normalizeYouTube('https://music.youtube.com/watch?v=OP3dA2GcAh8&si=123')
      ).toBe('https://www.youtube.com/watch?v=OP3dA2GcAh8');

      expect(normalizeYouTube('https://www.youtube.com/live/OP3dA2GcAh8?si=123')).toBe(
        'https://www.youtube.com/watch?v=OP3dA2GcAh8'
      );

      expect(normalizeYouTube('https://www.youtube.com/embed/OP3dA2GcAh8')).toBe(
        'https://www.youtube.com/watch?v=OP3dA2GcAh8'
      );
    });

    it('keeps Shorts form and preserves timestamp', () => {
      expect(
        normalizeYouTube('https://www.youtube.com/shorts/ShortID99?si=abc&t=12')
      ).toBe('https://www.youtube.com/shorts/ShortID99?t=12');
    });

    it('returns null for non-YouTube URLs', () => {
      expect(normalizeYouTube('https://vimeo.com/123456')).toBeNull();
      expect(normalizeYouTube('not a url')).toBeNull();
    });
  });

  describe('normalizeInstagram', () => {
    it('normalizes reel, reels, tv, and p URLs while stripping igsh', () => {
      expect(
        normalizeInstagram('https://www.instagram.com/reel/C8abc123/?igsh=xyz')
      ).toBe('https://www.instagram.com/reel/C8abc123/');

      expect(
        normalizeInstagram('https://instagram.com/reels/C8abc123?igshid=123')
      ).toBe('https://www.instagram.com/reel/C8abc123/');

      expect(
        normalizeInstagram('https://www.instagram.com/tv/C8tv999/?utm_source=ig')
      ).toBe('https://www.instagram.com/reel/C8tv999/');

      expect(
        normalizeInstagram('https://www.instagram.com/p/C8post123/?igsh=abc')
      ).toBe('https://www.instagram.com/p/C8post123/');
    });

    it('returns null for non-Instagram or profile URLs', () => {
      expect(normalizeInstagram('https://www.instagram.com/openai/')).toBeNull();
      expect(normalizeInstagram('https://example.com/reel/123')).toBeNull();
    });
  });

  describe('getHostname', () => {
    it('strips www. prefix', () => {
      expect(getHostname('https://www.medium.com/some-article')).toBe('medium.com');
    });
  });
});
