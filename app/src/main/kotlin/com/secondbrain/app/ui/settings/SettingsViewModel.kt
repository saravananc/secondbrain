package com.secondbrain.app.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.secondbrain.app.AppContainer
import com.secondbrain.app.data.local.SettingsStore
import com.secondbrain.app.data.media.PhotoPermissionState
import com.secondbrain.app.data.media.ScreenshotSyncManager
import com.secondbrain.app.data.media.ScreenshotSyncResult
import com.secondbrain.app.worker.ScreenshotSyncWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
  val enabled: Boolean = true,
  val permissionState: PhotoPermissionState = PhotoPermissionState.DENIED,
  val lastSyncAt: String? = null,
  val syncing: Boolean = false,
)

class SettingsViewModel(
  private val appContext: Context,
  private val settingsStore: SettingsStore,
  private val syncManager: ScreenshotSyncManager,
) : ViewModel() {

  private val permissionState = MutableStateFlow(syncManager.getPhotoPermissionState())
  private val syncing = MutableStateFlow(false)

  val uiState: StateFlow<SettingsUiState> = combine(
    settingsStore.autoScreenshotEnabled,
    permissionState,
    settingsStore.lastScreenshotSyncAt,
    syncing,
  ) { enabled, perm, lastSync, isSyncing ->
    SettingsUiState(
      enabled = enabled,
      permissionState = perm,
      lastSyncAt = lastSync,
      syncing = isSyncing,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = SettingsUiState(permissionState = syncManager.getPhotoPermissionState()),
  )

  fun refreshPermissionState() {
    permissionState.value = syncManager.getPhotoPermissionState()
  }

  fun disableSync(onMessage: (String) -> Unit) {
    viewModelScope.launch {
      settingsStore.setAutoScreenshotEnabled(false)
      ScreenshotSyncWorker.cancelObserver(appContext)
      onMessage("Screenshot sync paused")
    }
  }

  fun onPermissionGrantedAndSync(onMessage: (String) -> Unit) {
    viewModelScope.launch {
      syncing.value = true
      try {
        val state = syncManager.getPhotoPermissionState()
        permissionState.value = state
        if (state == PhotoPermissionState.DENIED) {
          settingsStore.setAutoScreenshotEnabled(false)
          ScreenshotSyncWorker.cancelObserver(appContext)
          onMessage("Photo permission denied")
          return@launch
        }

        settingsStore.setAutoScreenshotEnabled(true)
        ScreenshotSyncWorker.scheduleObserver(appContext)
        val result = syncManager.syncScreenshots()
        onMessage(formatSyncMessage(result, reportUpToDate = false))
      } finally {
        syncing.value = false
      }
    }
  }

  fun syncNow(onMessage: (String) -> Unit) {
    if (syncing.value) return
    viewModelScope.launch {
      syncing.value = true
      try {
        val state = syncManager.getPhotoPermissionState()
        permissionState.value = state
        if (state == PhotoPermissionState.DENIED) {
          onMessage("Enable photo access to sync screenshots")
          return@launch
        }
        if (!uiState.value.enabled) {
          settingsStore.setAutoScreenshotEnabled(true)
        }
        ScreenshotSyncWorker.scheduleObserver(appContext)
        val res = syncManager.syncScreenshots()
        onMessage(formatSyncMessage(res, reportUpToDate = true))
      } finally {
        syncing.value = false
      }
    }
  }

  private fun formatSyncMessage(res: ScreenshotSyncResult, reportUpToDate: Boolean): String = when {
    res.isFirstBaseline -> "Screenshot sync is on — new screenshots will appear here."
    res.added > 0 -> {
      val plural = if (res.added == 1) "screenshot" else "screenshots"
      "Added ${res.added} new $plural"
    }
    reportUpToDate -> "Already up to date"
    else -> "Screenshot sync enabled"
  }

  companion object {
    fun factory(container: AppContainer, appContext: Context): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          SettingsViewModel(
            appContext = appContext.applicationContext,
            settingsStore = container.settingsStore,
            syncManager = container.screenshotSyncManager,
          ) as T
      }
  }
}
