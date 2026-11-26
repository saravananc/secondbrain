package com.secondbrain.app.data.media

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.secondbrain.app.domain.classify.ShareUriGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

class MediaStorage(private val context: Context) {
  private val screenshotsDir: File
    get() = File(context.filesDir, SCREENSHOTS_DIR).apply {
      if (!exists()) mkdirs()
    }

  /**
   * Copies an external content:// image URI into app-private storage
   * (`filesDir/screenshots/<uuid>.<ext>`). Rejects file:// and self-owned authorities.
   */
  suspend fun importImage(sourceUri: Uri): String = withContext(Dispatchers.IO) {
    if (!ShareUriGuard.isSafeExternalContentUri(sourceUri.scheme, sourceUri.authority, context.packageName)) {
      throw SecurityException("Rejected unsafe or non-content image URI")
    }
    val ext = resolveExtension(sourceUri)
    val dest = File(screenshotsDir, "${UUID.randomUUID()}.$ext")
    val input = context.contentResolver.openInputStream(sourceUri)
      ?: throw IOException("Unable to open image stream")
    input.use { src ->
      dest.outputStream().use { dst ->
        src.copyTo(dst)
      }
    }
    Uri.fromFile(dest).toString()
  }

  fun deleteLocalImage(uriString: String) {
    runCatching {
      val parsed = Uri.parse(uriString)
      val filePath = parsed.path ?: return
      val target = File(filePath).canonicalFile
      val root = screenshotsDir.canonicalFile
      if (target.path.startsWith(root.path + File.separator) && target.exists()) {
        target.delete()
      }
    }
  }

  private fun resolveExtension(uri: Uri): String {
    val mime = context.contentResolver.getType(uri)
    val fromMime = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
    val candidate = (fromMime ?: MimeTypeMap.getFileExtensionFromUrl(uri.toString()))
      ?.lowercase()
      .orEmpty()
    return if (candidate in ALLOWED_EXTENSIONS) candidate else "jpg"
  }

  companion object {
    private const val SCREENSHOTS_DIR = "screenshots"
    private val ALLOWED_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "heic")
  }
}
