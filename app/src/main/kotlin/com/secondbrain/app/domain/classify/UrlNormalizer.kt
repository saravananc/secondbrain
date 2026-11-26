package com.secondbrain.app.domain.classify

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object UrlNormalizer {
  private val TRACKING_PARAMS = setOf("si", "igsh", "igshid", "feature", "fbclid", "pp")

  private val YOUTUBE_HOSTS = setOf(
    "youtube.com",
    "www.youtube.com",
    "m.youtube.com",
    "music.youtube.com",
    "youtu.be",
    "www.youtu.be",
  )

  private val INSTAGRAM_HOSTS = setOf(
    "instagram.com",
    "www.instagram.com",
    "m.instagram.com",
  )

  private val URL_REGEX = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
  private val TRAILING_PUNCT_REGEX = Regex("""[),.;:!?'">\]]+$""")
  private val VIDEO_ID_REGEX = Regex("""^[A-Za-z0-9_-]{3,}$""")
  private val IG_CODE_REGEX = Regex("""^[A-Za-z0-9_-]+$""")

  fun extractFirstUrl(text: String): String? {
    val match = URL_REGEX.find(text) ?: return null
    val trimmed = match.value.replace(TRAILING_PUNCT_REGEX, "")
    return trimmed.ifEmpty { null }
  }

  fun stripTracking(rawUrl: String): String {
    return try {
      val uri = URI(rawUrl.trim())
      val query = uri.rawQuery ?: return uri.toString()
      val keptParams = parseQueryParams(query).filterNot { (key, _) ->
        val lower = key.lowercase()
        lower.startsWith("utm_") || lower in TRACKING_PARAMS
      }
      val newQuery = if (keptParams.isEmpty()) null else encodeQueryParams(keptParams)
      URI(
        uri.scheme,
        uri.rawAuthority,
        uri.rawPath,
        newQuery,
        uri.rawFragment,
      ).toString()
    } catch (_: Exception) {
      rawUrl.trim()
    }
  }

  fun normalizeYouTube(rawUrl: String): String? {
    return try {
      val cleaned = stripTracking(rawUrl)
      val uri = URI(cleaned)
      val host = uri.host?.lowercase() ?: return null
      if (host !in YOUTUBE_HOSTS) return null

      val segments = (uri.path ?: "").split('/').filter { it.isNotEmpty() }
      val params = parseQueryParams(uri.rawQuery).toMap()

      var videoId: String? = null
      var isShort = false

      if (host == "youtu.be" || host == "www.youtu.be") {
        videoId = segments.firstOrNull()
      } else if (segments.firstOrNull() == "watch") {
        videoId = params["v"]
      } else if (segments.firstOrNull() == "shorts" && segments.size >= 2) {
        videoId = segments[1]
        isShort = true
      } else if ((segments.firstOrNull() == "live" || segments.firstOrNull() == "embed") && segments.size >= 2) {
        videoId = segments[1]
      }

      if (videoId == null || !VIDEO_ID_REGEX.matches(videoId)) return null

      val timestamp = params["t"]
      val encodedId = encodeParam(videoId)
      if (isShort) {
        val base = "https://www.youtube.com/shorts/$videoId"
        if (!timestamp.isNullOrEmpty()) "$base?t=${encodeParam(timestamp)}" else base
      } else {
        val base = "https://www.youtube.com/watch?v=$encodedId"
        if (!timestamp.isNullOrEmpty()) "$base&t=${encodeParam(timestamp)}" else base
      }
    } catch (_: Exception) {
      null
    }
  }

  fun normalizeInstagram(rawUrl: String): String? {
    return try {
      val cleaned = stripTracking(rawUrl)
      val uri = URI(cleaned)
      val host = uri.host?.lowercase() ?: return null
      if (host !in INSTAGRAM_HOSTS) return null

      val segments = (uri.path ?: "").split('/').filter { it.isNotEmpty() }
      if (segments.size < 2) return null

      val kind = segments[0].lowercase()
      val code = segments[1]
      if (!IG_CODE_REGEX.matches(code)) return null

      when (kind) {
        "reel", "reels", "tv" -> "https://www.instagram.com/reel/$code/"
        "p" -> "https://www.instagram.com/p/$code/"
        else -> null
      }
    } catch (_: Exception) {
      null
    }
  }

  fun getHostname(rawUrl: String): String? {
    return try {
      val host = URI(rawUrl.trim()).host ?: return null
      host.removePrefix("www.").removePrefix("WWW.").lowercase().ifEmpty { null }
    } catch (_: Exception) {
      null
    }
  }

  private fun parseQueryParams(rawQuery: String?): List<Pair<String, String>> {
    if (rawQuery.isNullOrEmpty()) return emptyList()
    return rawQuery.split('&').filter { it.isNotEmpty() }.map { pair ->
      val idx = pair.indexOf('=')
      if (idx >= 0) {
        decodeParam(pair.substring(0, idx)) to decodeParam(pair.substring(idx + 1))
      } else {
        decodeParam(pair) to ""
      }
    }
  }

  private fun encodeQueryParams(params: List<Pair<String, String>>): String =
    params.joinToString("&") { (k, v) ->
      if (v.isEmpty()) encodeParam(k) else "${encodeParam(k)}=${encodeParam(v)}"
    }

  private fun decodeParam(value: String): String =
    URLDecoder.decode(value, StandardCharsets.UTF_8.name())

  private fun encodeParam(value: String): String =
    URLEncoder.encode(value, StandardCharsets.UTF_8.name())
}
