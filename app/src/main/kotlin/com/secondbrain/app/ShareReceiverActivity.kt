package com.secondbrain.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.BadParcelableException
import android.os.Bundle
import android.widget.Toast
import androidx.core.content.IntentCompat
import com.secondbrain.app.domain.classify.ClassifyInput
import com.secondbrain.app.domain.classify.ItemClassifier
import com.secondbrain.app.domain.classify.ShareUriGuard
import com.secondbrain.app.domain.model.ItemSource
import com.secondbrain.app.domain.model.ItemType
import com.secondbrain.app.domain.model.NewItem
import com.secondbrain.app.worker.YouTubeEnrichWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Lightweight translucent receiver for OS Sharesheet ACTION_SEND / ACTION_SEND_MULTIPLE.
 * Saves straight to Room and finishes without pulling the user out of the source app.
 */
class ShareReceiverActivity : Activity() {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val incoming = intent
    if (incoming == null || incoming.action !in SUPPORTED_ACTIONS) {
      finish()
      return
    }

    val container = (application as SecondBrainApp).container
    scope.launch {
      val message = withContext(Dispatchers.IO) {
        processIntent(incoming, container)
      }
      if (message != null) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
      }
      finish()
    }
  }

  override fun onDestroy() {
    scope.cancel()
    super.onDestroy()
  }

  private suspend fun processIntent(intent: Intent, container: AppContainer): String? {
    container.repository.seedIfNeeded()

    return when (intent.action) {
      Intent.ACTION_SEND -> {
        val mime = intent.type.orEmpty()
        if (mime.startsWith("image/")) {
          val streamUri = try {
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
          } catch (_: BadParcelableException) {
            null
          } catch (_: RuntimeException) {
            null
          } ?: return null
          return saveImage(streamUri, mime, container)
        }

        val extraText = runCatching {
          intent.getStringExtra(Intent.EXTRA_TEXT)
            ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            ?: ""
        }.getOrDefault("")
        val extraSubject = runCatching {
          intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
        }.getOrDefault("")
        val rawText = if (extraSubject.isNotBlank() && extraSubject !in extraText && extraText.isNotBlank()) {
          "$extraSubject $extraText".trim()
        } else {
          extraText.ifBlank { extraSubject }.trim()
        }
        if (rawText.isEmpty()) return null

        val classified = ItemClassifier.classify(ClassifyInput(text = rawText))
        val result = container.repository.addItem(
          NewItem(
            type = classified.type,
            title = classified.title,
            content = classified.content,
            tag = classified.tag,
            source = ItemSource.SHARE_SHEET,
            sourceRef = classified.sourceRef,
          ),
        )
        if (!result.duplicate && result.item.type == ItemType.YOUTUBE) {
          YouTubeEnrichWorker.enqueue(applicationContext, result.item.id, result.item.content)
        }
        if (result.duplicate) "Already in your Second Brain" else "Auto-saved to Second Brain"
      }

      Intent.ACTION_SEND_MULTIPLE -> {
        val mime = intent.type.orEmpty()
        if (!mime.startsWith("image/")) return null
        val uris = try {
          IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        } catch (_: BadParcelableException) {
          null
        } catch (_: RuntimeException) {
          null
        } ?: return null

        var saved = 0
        for (uri in uris.take(MAX_SHARED_IMAGES)) {
          if (!ShareUriGuard.isSafeExternalContentUri(uri.scheme, uri.authority, packageName)) {
            continue
          }
          runCatching {
            val localUri = container.mediaStorage.importImage(uri)
            val classified = ItemClassifier.classify(ClassifyInput(imageUri = localUri, mimeType = mime))
            container.repository.addItem(
              NewItem(
                type = classified.type,
                title = classified.title,
                content = classified.content,
                tag = classified.tag,
                source = ItemSource.SHARE_SHEET,
                sourceRef = classified.sourceRef,
              ),
            )
            saved += 1
          }
        }
        if (saved > 0) "Saved $saved image(s) to Second Brain" else null
      }

      else -> null
    }
  }

  private suspend fun saveImage(uri: Uri, mime: String, container: AppContainer): String? {
    if (!ShareUriGuard.isSafeExternalContentUri(uri.scheme, uri.authority, packageName)) {
      return "Couldn't save — try again"
    }
    return runCatching {
      val localUri = container.mediaStorage.importImage(uri)
      val classified = ItemClassifier.classify(ClassifyInput(imageUri = localUri, mimeType = mime))
      val result = container.repository.addItem(
        NewItem(
          type = classified.type,
          title = classified.title,
          content = classified.content,
          tag = classified.tag,
          source = ItemSource.SHARE_SHEET,
          sourceRef = classified.sourceRef,
        ),
      )
      if (result.duplicate) "Already in your Second Brain" else "Auto-saved to Second Brain"
    }.getOrElse {
      "Couldn't save — try again"
    }
  }

  companion object {
    private val SUPPORTED_ACTIONS = setOf(Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE)
    private const val MAX_SHARED_IMAGES = 20
  }
}
