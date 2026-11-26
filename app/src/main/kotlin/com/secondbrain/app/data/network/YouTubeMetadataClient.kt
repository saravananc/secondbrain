package com.secondbrain.app.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object YouTubeMetadataClient {
  private const val TIMEOUT_MS = 4_000

  suspend fun fetchTitle(youtubeUrl: String): String? = withContext(Dispatchers.IO) {
    runCatching {
      val encoded = URLEncoder.encode(youtubeUrl, StandardCharsets.UTF_8.name())
      val url = URL("https://www.youtube.com/oembed?url=$encoded&format=json")
      val conn = (url.openConnection() as HttpURLConnection).apply {
        connectTimeout = TIMEOUT_MS
        readTimeout = TIMEOUT_MS
        requestMethod = "GET"
      }
      try {
        if (conn.responseCode !in 200..299) return@runCatching null
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val title = JSONObject(body).optString("title").trim()
        title.ifEmpty { null }
      } finally {
        conn.disconnect()
      }
    }.getOrNull()
  }
}
