package com.secondbrain.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "second_brain_settings",
)

class SettingsStore(private val context: Context) {
  private val autoScreenshotKey = booleanPreferencesKey("auto_screenshot_enabled")
  private val lastSyncKey = stringPreferencesKey("screenshot_last_sync_at")
  private val seededKey = booleanPreferencesKey("seeded")

  val autoScreenshotEnabled: Flow<Boolean> =
    context.settingsDataStore.data.map { prefs -> prefs[autoScreenshotKey] ?: true }

  val lastScreenshotSyncAt: Flow<String?> =
    context.settingsDataStore.data.map { prefs -> prefs[lastSyncKey] }

  suspend fun isAutoScreenshotEnabled(): Boolean = autoScreenshotEnabled.first()

  suspend fun setAutoScreenshotEnabled(enabled: Boolean) {
    context.settingsDataStore.edit { prefs ->
      prefs[autoScreenshotKey] = enabled
    }
  }

  suspend fun getLastScreenshotSyncAt(): String? = lastScreenshotSyncAt.first()

  suspend fun setLastScreenshotSyncAt(iso: String) {
    context.settingsDataStore.edit { prefs ->
      prefs[lastSyncKey] = iso
    }
  }

  suspend fun isSeeded(): Boolean =
    context.settingsDataStore.data.map { prefs -> prefs[seededKey] ?: false }.first()

  suspend fun markSeeded() {
    context.settingsDataStore.edit { prefs ->
      prefs[seededKey] = true
    }
  }
}
