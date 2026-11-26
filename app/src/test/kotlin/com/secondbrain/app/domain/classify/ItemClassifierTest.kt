package com.secondbrain.app.domain.classify

import com.secondbrain.app.domain.model.ItemType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ItemClassifierTest {
  @Test
  fun `classifies YouTube watch URL without caption`() {
    val res = ItemClassifier.classify(
      ClassifyInput(text = "https://youtu.be/OP3dA2GcAh8?si=tracking"),
    )
    assertEquals(
      ClassifyResult(
        type = ItemType.YOUTUBE,
        tag = "YouTube",
        title = "YouTube video",
        content = "https://www.youtube.com/watch?v=OP3dA2GcAh8",
        sourceRef = "https://www.youtube.com/watch?v=OP3dA2GcAh8",
      ),
      res,
    )
  }

  @Test
  fun `classifies YouTube Short with caption truncated to 80 chars`() {
    val longCaption =
      "Amazing deep-dive into building personal knowledge systems in Jetpack Compose and Kotlin!"
    val res = ItemClassifier.classify(
      ClassifyInput(text = "$longCaption https://www.youtube.com/shorts/AbC123xyz?si=1"),
    )
    assertEquals(ItemType.YOUTUBE, res.type)
    assertEquals("YouTube", res.tag)
    assertTrue(res.title.length <= 80)
    assertEquals(longCaption.take(80).trimEnd(), res.title)
    assertEquals("https://www.youtube.com/shorts/AbC123xyz", res.content)
    assertEquals("https://www.youtube.com/shorts/AbC123xyz", res.sourceRef)
  }

  @Test
  fun `classifies YouTube Short without caption`() {
    val res = ItemClassifier.classify(
      ClassifyInput(text = "https://www.youtube.com/shorts/AbC123xyz"),
    )
    assertEquals("YouTube Short", res.title)
  }

  @Test
  fun `classifies Instagram Reel with and without caption`() {
    val withoutCaption = ItemClassifier.classify(
      ClassifyInput(text = "https://www.instagram.com/reel/C8ReelCode/?igsh=abc"),
    )
    assertEquals(
      ClassifyResult(
        type = ItemType.REEL,
        tag = "Reels",
        title = "Instagram Reel",
        content = "https://www.instagram.com/reel/C8ReelCode/",
        sourceRef = "https://www.instagram.com/reel/C8ReelCode/",
      ),
      withoutCaption,
    )

    val withCaption = ItemClassifier.classify(
      ClassifyInput(text = "Morning stretch routine https://www.instagram.com/reels/C8ReelCode/"),
    )
    assertEquals(ItemType.REEL, withCaption.type)
    assertEquals("Morning stretch routine", withCaption.title)
  }

  @Test
  fun `classifies image URI as screenshot`() {
    val fixedMillis = Instant.parse("2026-11-25T10:30:00.000Z").toEpochMilli()
    val res = ItemClassifier.classify(
      ClassifyInput(
        imageUri = "file:///app/files/screenshots/123.png",
        mimeType = "image/png",
        nowMillis = fixedMillis,
      ),
    )
    assertEquals(ItemType.SCREENSHOT, res.type)
    assertEquals("Screenshot", res.tag)
    assertTrue(res.title.startsWith("Screenshot · "))
    assertEquals("file:///app/files/screenshots/123.png", res.content)
    assertNull(res.sourceRef)
  }

  @Test
  fun `classifies other URLs as note with hostname title and tag Shared`() {
    val raw = "Great read: https://www.medium.com/design/systems-thinking"
    val res = ItemClassifier.classify(ClassifyInput(text = raw))
    assertEquals(
      ClassifyResult(
        type = ItemType.NOTE,
        tag = "Shared",
        title = "medium.com",
        content = raw,
        sourceRef = null,
      ),
      res,
    )
  }

  @Test
  fun `classifies plain text with Shared for share sheet and Note for manual`() {
    val body = "First line of my note\nSecond line details"
    val shared = ItemClassifier.classify(ClassifyInput(text = body))
    assertEquals("Shared", shared.tag)
    assertEquals("First line of my note", shared.title)
    assertNull(shared.sourceRef)

    val manual = ItemClassifier.classify(ClassifyInput(text = body, isManual = true))
    assertEquals("Note", manual.tag)
    assertEquals("First line of my note", manual.title)
  }
}
