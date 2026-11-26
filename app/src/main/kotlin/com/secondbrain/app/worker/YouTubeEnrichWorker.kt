package com.secondbrain.app.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.secondbrain.app.SecondBrainApp
import com.secondbrain.app.data.network.YouTubeMetadataClient

class YouTubeEnrichWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val itemId = inputData.getString(KEY_ITEM_ID) ?: return Result.failure()
    val url = inputData.getString(KEY_URL) ?: return Result.failure()

    val title = YouTubeMetadataClient.fetchTitle(url) ?: return Result.success()
    val repo = (applicationContext as SecondBrainApp).container.repository
    repo.updateTitle(itemId, title)
    return Result.success()
  }

  companion object {
    private const val KEY_ITEM_ID = "item_id"
    private const val KEY_URL = "url"

    fun enqueue(context: Context, itemId: String, youtubeUrl: String) {
      val request = OneTimeWorkRequestBuilder<YouTubeEnrichWorker>()
        .setConstraints(
          Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build(),
        )
        .setInputData(
          workDataOf(
            KEY_ITEM_ID to itemId,
            KEY_URL to youtubeUrl,
          ),
        )
        .build()

      WorkManager.getInstance(context.applicationContext)
        .enqueueUniqueWork("yt_enrich_$itemId", ExistingWorkPolicy.REPLACE, request)
    }
  }
}
