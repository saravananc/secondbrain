package com.secondbrain.app.worker

import android.content.Context
import android.provider.MediaStore
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.secondbrain.app.SecondBrainApp
import java.util.concurrent.TimeUnit

class ScreenshotSyncWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val container = (applicationContext as SecondBrainApp).container
    container.screenshotSyncManager.syncScreenshots()

    if (container.settingsStore.isAutoScreenshotEnabled() &&
      container.screenshotSyncManager.hasReadablePhotoAccess()
    ) {
      scheduleObserver(applicationContext)
    }
    return Result.success()
  }

  companion object {
    private const val UNIQUE_WORK_NAME = "second_brain_screenshot_observer"

    fun scheduleObserver(context: Context) {
      val constraints = Constraints.Builder()
        .addContentUriTrigger(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true)
        .setTriggerContentUpdateDelay(2, TimeUnit.SECONDS)
        .setTriggerContentMaxDelay(10, TimeUnit.SECONDS)
        .build()

      val request = OneTimeWorkRequestBuilder<ScreenshotSyncWorker>()
        .setConstraints(constraints)
        .build()

      WorkManager.getInstance(context.applicationContext)
        .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelObserver(context: Context) {
      WorkManager.getInstance(context.applicationContext)
        .cancelUniqueWork(UNIQUE_WORK_NAME)
    }
  }
}
