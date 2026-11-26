package com.secondbrain.app

import android.app.Application
import android.content.Context
import com.secondbrain.app.data.local.SecondBrainDatabase
import com.secondbrain.app.data.local.SettingsStore
import com.secondbrain.app.data.media.MediaStorage
import com.secondbrain.app.data.media.ScreenshotSyncManager
import com.secondbrain.app.data.repository.ItemsRepository
import com.secondbrain.app.domain.brain.LocalBrainEngine
import com.secondbrain.app.domain.model.BrainEngine
import com.secondbrain.app.worker.ScreenshotSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
  private val appContext = context.applicationContext
  val database: SecondBrainDatabase = SecondBrainDatabase.getInstance(appContext)
  val settingsStore: SettingsStore = SettingsStore(appContext)
  val mediaStorage: MediaStorage = MediaStorage(appContext)
  val repository: ItemsRepository = ItemsRepository(
    dao = database.itemDao(),
    settingsStore = settingsStore,
    mediaStorage = mediaStorage,
  )
  val brainEngine: BrainEngine = LocalBrainEngine(repository)
  val screenshotSyncManager: ScreenshotSyncManager = ScreenshotSyncManager(
    context = appContext,
    settingsStore = settingsStore,
    mediaStorage = mediaStorage,
    repository = repository,
  )
}

class SecondBrainApp : Application() {
  lateinit var container: AppContainer
    private set

  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    appScope.launch {
      container.repository.seedIfNeeded()
      if (container.settingsStore.isAutoScreenshotEnabled() &&
        container.screenshotSyncManager.hasReadablePhotoAccess()
      ) {
        ScreenshotSyncWorker.scheduleObserver(this@SecondBrainApp)
      }
    }
  }
}
