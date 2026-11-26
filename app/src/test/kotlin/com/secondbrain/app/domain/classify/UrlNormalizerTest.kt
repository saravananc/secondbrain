package com.secondbrain.app.domain.classify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlNormalizerTest {
  @Test
  fun `extractFirstUrl trims trailing punctuation`() {
    assertEquals(
      "https://youtu.be/dQw4w9WgXcQ?si=abc",
      UrlNormalizer.extractFirstUrl("Check out this cool video: https://youtu.be/dQw4w9WgXcQ?si=abc)."),
    )
    assertEquals(
      "https://example.com/post?id=1",
      UrlNormalizer.extractFirstUrl("Great thread (https://example.com/post?id=1), worth reading!"),
    )
    assertNull(UrlNormalizer.extractFirstUrl("Buy milk and eggs tomorrow"))
    assertNull(UrlNormalizer.extractFirstUrl(""))
  }

  @Test
  fun `stripTracking removes tracking params while preserving meaningful ones`() {
    val cleaned = UrlNormalizer.stripTracking(
      "https://www.youtube.com/watch?v=abc123&si=track1&utm_source=share&utm_medium=android&t=42&feature=shared&pp=ygUQ",
    )
    assertEquals("https://www.youtube.com/watch?v=abc123&t=42", cleaned)
  }

  @Test
  fun `normalizeYouTube handles standard, youtu_be, m, music, live, embed, and shorts`() {
    assertEquals(
      "https://www.youtube.com/watch?v=OP3dA2GcAh8",
      UrlNormalizer.normalizeYouTube("https://www.youtube.com/watch?v=OP3dA2GcAh8&si=xyz"),
    )
    assertEquals(
      "https://www.youtube.com/watch?v=OP3dA2GcAh8&t=90",
      UrlNormalizer.normalizeYouTube("https://youtu.be/OP3dA2GcAh8?si=abc&t=90"),
    )
    assertEquals(
      "https://www.youtube.com/watch?v=OP3dA2GcAh8",
      UrlNormalizer.normalizeYouTube("https://m.youtube.com/watch?v=OP3dA2GcAh8"),
    )
    assertEquals(
      "https://www.youtube.com/watch?v=OP3dA2GcAh8",
      UrlNormalizer.normalizeYouTube("https://music.youtube.com/watch?v=OP3dA2GcAh8&si=123"),
    )
    assertEquals(
      "https://www.youtube.com/watch?v=OP3dA2GcAh8",
      UrlNormalizer.normalizeYouTube("https://www.youtube.com/live/OP3dA2GcAh8?si=123"),
    )
    assertEquals(
      "https://www.youtube.com/watch?v=OP3dA2GcAh8",
      UrlNormalizer.normalizeYouTube("https://www.youtube.com/embed/OP3dA2GcAh8"),
    )
    assertEquals(
      "https://www.youtube.com/shorts/ShortID99?t=12",
      UrlNormalizer.normalizeYouTube("https://www.youtube.com/shorts/ShortID99?si=abc&t=12"),
    )
    assertNull(UrlNormalizer.normalizeYouTube("https://vimeo.com/123456"))
    assertNull(UrlNormalizer.normalizeYouTube("not a url"))
  }

  @Test
  fun `normalizeInstagram normalizes reel, reels, tv, and p URLs`() {
    assertEquals(
      "https://www.instagram.com/reel/C8abc123/",
      UrlNormalizer.normalizeInstagram("https://www.instagram.com/reel/C8abc123/?igsh=xyz"),
    )
    assertEquals(
      "https://www.instagram.com/reel/C8abc123/",
      UrlNormalizer.normalizeInstagram("https://instagram.com/reels/C8abc123?igshid=123"),
    )
    assertEquals(
      "https://www.instagram.com/reel/C8tv999/",
      UrlNormalizer.normalizeInstagram("https://www.instagram.com/tv/C8tv999/?utm_source=ig"),
    )
    assertEquals(
      "https://www.instagram.com/p/C8post123/",
      UrlNormalizer.normalizeInstagram("https://www.instagram.com/p/C8post123/?igsh=abc"),
    )
    assertNull(UrlNormalizer.normalizeInstagram("https://www.instagram.com/openai/"))
    assertNull(UrlNormalizer.normalizeInstagram("https://example.com/reel/123"))
  }

  @Test
  fun `getHostname strips www prefix`() {
    assertEquals("medium.com", UrlNormalizer.getHostname("https://www.medium.com/some-article"))
  }
}
