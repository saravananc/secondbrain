package com.secondbrain.app.data.media

import android.Manifest
import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.secondbrain.app.data.local.SettingsStore
import com.secondbrain.app.data.repository.ItemsRepository
import com.secondbrain.app.domain.classify.ClassifyInput
import com.secondbrain.app.domain.classify.ItemClassifier
import com.secondbrain.app.domain.model.ItemSource
import com.secondbrain.app.domain.model.ItemType
import com.secondbrain.app.domain.model.NewItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant

enum class PhotoPermissionState {
  GRANTED,
  LIMITED,
  DENIED,
}

data class ScreenshotSyncResult(
  val added: Int = 0,
  val isFirstBaseline: Boolean = false,
  val skippedNoPermission: Boolean = false,
)

class ScreenshotSyncManager(
  private val context: Context,
  private val settingsStore: SettingsStore,
  private val mediaStorage: MediaStorage,
  private val repository: ItemsRepository,
) {
  private val syncMutex = Mutex()

  fun getPhotoPermissionState(): PhotoPermissionState {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      val full = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_MEDIA_IMAGES,
      ) == PackageManager.PERMISSION_GRANTED
      if (full) return PhotoPermissionState.GRANTED

      val partial = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
      ) == PackageManager.PERMISSION_GRANTED
      return if (partial) PhotoPermissionState.LIMITED else PhotoPermissionState.DENIED
    }

    val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      Manifest.permission.READ_MEDIA_IMAGES
    } else {
      Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val granted = ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    return if (granted) PhotoPermissionState.GRANTED else PhotoPermissionState.DENIED
  }

  fun hasReadablePhotoAccess(): Boolean = getPhotoPermissionState() != PhotoPermissionState.DENIED

  fun requiredPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
      Manifest.permission.READ_MEDIA_IMAGES,
      Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    )
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
      Manifest.permission.READ_MEDIA_IMAGES,
    )
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
  }

  fun shouldShowRationale(activity: Activity): Boolean =
    requiredPermissions().any { perm ->
      ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
    }

  suspend fun syncScreenshots(): ScreenshotSyncResult = withContext(Dispatchers.IO) {
    if (!syncMutex.tryLock()) {
      return@withContext ScreenshotSyncResult()
    }
    try {
      if (!settingsStore.isAutoScreenshotEnabled()) {
        return@withContext ScreenshotSyncResult()
      }
      if (!hasReadablePhotoAccess()) {
        return@withContext ScreenshotSyncResult(skippedNoPermission = true)
      }

      val lastSyncIso = settingsStore.getLastScreenshotSyncAt()
      if (lastSyncIso == null) {
        settingsStore.setLastScreenshotSyncAt(Instant.now().toString())
        return@withContext ScreenshotSyncResult(isFirstBaseline = true)
      }

      val lastSyncMs = runCatching { Instant.parse(lastSyncIso).toEpochMilli() }.getOrNull()
      val sinceMs = if (lastSyncMs != null) {
        (lastSyncMs - CLOCK_SKEW_OVERLAP_MS).coerceAtLeast(0L)
      } else {
        System.currentTimeMillis() - CLOCK_SKEW_OVERLAP_MS
      }

      val candidates = queryScreenshotCandidates(sinceMs)
      var added = 0
      var newestProcessedMs = 0L

      for (candidate in candidates) {
        val assetKey = candidate.id.toString()
        if (repository.hasSourceRef(ItemSource.AUTO_SCREENSHOT, assetKey)) {
          if (candidate.createdMs > newestProcessedMs) newestProcessedMs = candidate.createdMs
          continue
        }

        runCatching {
          val contentUri = ContentUris.withAppendedId(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            candidate.id,
          )
          val localUri = mediaStorage.importImage(contentUri)
          val classified = ItemClassifier.classify(
            ClassifyInput(imageUri = localUri, nowMillis = candidate.createdMs),
          )
          val result = repository.addItem(
            NewItem(
              type = ItemType.SCREENSHOT,
              title = classified.title,
              content = classified.content,
              tag = "",
              source = ItemSource.AUTO_SCREENSHOT,
              sourceRef = assetKey,
              createdAt = Instant.ofEpochMilli(candidate.createdMs).toString(),
            ),
          )
          if (!result.duplicate) added += 1
          if (candidate.createdMs > newestProcessedMs) newestProcessedMs = candidate.createdMs
        }
      }

      if (newestProcessedMs > 0L) {
        settingsStore.setLastScreenshotSyncAt(Instant.ofEpochMilli(newestProcessedMs).toString())
      }

      ScreenshotSyncResult(added = added)
    } catch (_: SecurityException) {
      ScreenshotSyncResult(skippedNoPermission = true)
    } catch (_: Exception) {
      ScreenshotSyncResult()
    } finally {
      syncMutex.unlock()
    }
  }

  private data class Candidate(val id: Long, val createdMs: Long)

  private fun queryScreenshotCandidates(sinceMs: Long): List<Candidate> {
    val sinceSec = sinceMs / 1000L
    val projection = buildList {
      add(MediaStore.Images.Media._ID)
      add(MediaStore.Images.Media.DISPLAY_NAME)
      add(MediaStore.Images.Media.DATE_ADDED)
      add(MediaStore.Images.Media.DATE_TAKEN)
      add(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        add(MediaStore.Images.Media.RELATIVE_PATH)
      }
    }.toTypedArray()

    val selection = "${MediaStore.Images.Media.DATE_ADDED} >= ?"
    val selectionArgs = arrayOf(sinceSec.toString())
    val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

    val bucketMatches = mutableListOf<Candidate>()
    val filenameMatches = mutableListOf<Candidate>()

    context.contentResolver.query(
      MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
      projection,
      selection,
      selectionArgs,
      sortOrder,
    )?.use { cursor ->
      val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
      val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
      val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
      val takenCol = cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
      val bucketCol = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
      val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
      } else {
        -1
      }

      var scanned = 0
      while (cursor.moveToNext() && scanned < MAX_ASSETS_PER_RUN) {
        scanned++
        val id = cursor.getLong(idCol)
        val name = cursor.getString(nameCol).orEmpty()
        val bucket = if (bucketCol >= 0) cursor.getString(bucketCol).orEmpty() else ""
        val relPath = if (relPathCol >= 0) cursor.getString(relPathCol).orEmpty() else ""

        val dateTaken = if (takenCol >= 0) cursor.getLong(takenCol) else 0L
        val dateAddedMs = cursor.getLong(addedCol) * 1000L
        val createdMs = when {
          dateTaken > 0L -> dateTaken
          dateAddedMs > 0L -> dateAddedMs
          else -> System.currentTimeMillis()
        }

        val isScreenshotFolder =
          "screenshot" in bucket.lowercase() || "screenshot" in relPath.lowercase()
        if (isScreenshotFolder) {
          bucketMatches += Candidate(id, createdMs)
        } else if ("screenshot" in name.lowercase()) {
          filenameMatches += Candidate(id, createdMs)
        }
      }
    }

    return if (bucketMatches.isNotEmpty()) bucketMatches else filenameMatches
  }

  companion object {
    private const val MAX_ASSETS_PER_RUN = 200
    private const val CLOCK_SKEW_OVERLAP_MS = 60_000L
  }
}
