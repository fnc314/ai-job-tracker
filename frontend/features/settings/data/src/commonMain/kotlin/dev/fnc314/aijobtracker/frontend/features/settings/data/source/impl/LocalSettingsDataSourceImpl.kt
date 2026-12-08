package dev.fnc314.aijobtracker.frontend.features.settings.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettings
import dev.fnc314.aijobtracker.frontend.core.data.source.LocalDataSource
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.features.settings.data.source.LocalSettingsDataSource
import kotlinx.serialization.json.Json

internal class LocalSettingsDataSourceImpl(private val localDataSource: LocalDataSource) : LocalSettingsDataSource {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  override fun getSettings(): AppSettings = try {
    val raw = localDataSource.getString(KEY_SETTINGS)
    if (!raw.isNullOrBlank()) {
      json.decodeFromString<AppSettings>(raw)
    } else {
      AppSettings()
    }
  } catch (
    @Suppress("TooGenericExceptionCaught")
    e: Exception,
  ) {
    AppLogger.e(TAG, e) { "Failed to decode settings, returning defaults" }
    AppSettings()
  }

  override fun saveSettings(settings: AppSettings) {
    try {
      val encoded = json.encodeToString(AppSettings.serializer(), settings)
      localDataSource.putString(KEY_SETTINGS, encoded)
      AppLogger.d(TAG) { "Saved settings" }
    } catch (
      @Suppress("TooGenericExceptionCaught")
      e: Exception,
    ) {
      AppLogger.e(TAG, e) { "Failed to save settings" }
    }
  }

  private companion object {
    private const val TAG = "LocalSettingsDS"
    private const val KEY_SETTINGS = "job_tracker_app_settings"
  }
}
