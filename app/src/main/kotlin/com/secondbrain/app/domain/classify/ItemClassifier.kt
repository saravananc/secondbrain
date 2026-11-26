package com.secondbrain.app.domain.classify

import com.secondbrain.app.domain.model.ItemType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ClassifyInput(
  val text: String? = null,
  val imageUri: String? = null,
  val mimeType: String? = null,
  val isManual: Boolean = false,
  val nowMillis: Long = System.currentTimeMillis(),
)

data class ClassifyResult(
  val type: ItemType,
  val tag: String,
  val title: String,
  val content: String,
  val sourceRef: String?,
)

object ItemClassifier {
  private val SCREENSHOT_TITLE_FMT =
    DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault())
  private val LEADING_SEP = Regex("""^[-–—:|]+\s*""")
  private val TRAILING_SEP = Regex("""\s*[-–—:|]+$""")
  private val WHITESPACE = Regex("""\s+""")
  private val NEWLINE = Regex("""\r?\n""")

  fun classify(input: ClassifyInput): ClassifyResult {
    if (!input.imageUri.isNullOrBlank()) {
      val timestamp = formatScreenshotTimestamp(input.nowMillis)
      return ClassifyResult(
        type = ItemType.SCREENSHOT,
        tag = "Screenshot",
        title = "Screenshot · $timestamp",
        content = input.imageUri,
        sourceRef = null,
      )
    }

    val rawText = (input.text ?: "").trim()
    val firstUrl = UrlNormalizer.extractFirstUrl(rawText)

    if (firstUrl != null) {
      val youtubeUrl = UrlNormalizer.normalizeYouTube(firstUrl)
      if (youtubeUrl != null) {
        val caption = extractCaption(rawText, firstUrl)
        val fallbackTitle =
          if ("/shorts/" in youtubeUrl) "YouTube Short" else "YouTube video"
        return ClassifyResult(
          type = ItemType.YOUTUBE,
          tag = "YouTube",
          title = if (caption.isNotEmpty()) truncate(caption, 80) else fallbackTitle,
          content = youtubeUrl,
          sourceRef = youtubeUrl,
        )
      }

      val instagramUrl = UrlNormalizer.normalizeInstagram(firstUrl)
      if (instagramUrl != null) {
        val caption = extractCaption(rawText, firstUrl)
        return ClassifyResult(
          type = ItemType.REEL,
          tag = "Reels",
          title = if (caption.isNotEmpty()) truncate(caption, 80) else "Instagram Reel",
          content = instagramUrl,
          sourceRef = instagramUrl,
        )
      }

      val host = UrlNormalizer.getHostname(firstUrl)
      return ClassifyResult(
        type = ItemType.NOTE,
        tag = "Shared",
        title = host ?: "Shared link",
        content = rawText,
        sourceRef = null,
      )
    }

    val firstLine = rawText
      .split(NEWLINE)
      .map { it.trim() }
      .firstOrNull { it.isNotEmpty() }
      ?: "Untitled note"

    return ClassifyResult(
      type = ItemType.NOTE,
      tag = if (input.isManual) "Note" else "Shared",
      title = truncate(firstLine, 80),
      content = rawText,
      sourceRef = null,
    )
  }

  private fun extractCaption(fullText: String, matchedUrl: String): String =
    fullText
      .replace(matchedUrl, " ")
      .replace(WHITESPACE, " ")
      .trim()
      .replace(LEADING_SEP, "")
      .replace(TRAILING_SEP, "")
      .trim()

  private fun truncate(text: String, maxLen: Int): String {
    if (text.length <= maxLen) return text
    return text.substring(0, maxLen).trimEnd()
  }

  private fun formatScreenshotTimestamp(nowMillis: Long): String {
    return try {
      Instant.ofEpochMilli(nowMillis)
        .atZone(ZoneId.systemDefault())
        .format(SCREENSHOT_TITLE_FMT)
    } catch (_: Exception) {
      Instant.ofEpochMilli(nowMillis).toString().take(16).replace('T', ' ')
    }
  }
}
