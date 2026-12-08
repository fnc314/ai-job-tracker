package dev.fnc314.aijobtracker.frontend.core.data.settings

import kotlinx.browser.localStorage

public actual fun createSettingsStorage(): SettingsStorage = WasmJsSettingsStorage()

private class WasmJsSettingsStorage : SettingsStorage {
  override fun getString(key: String): String? = try {
    localStorage.getItem(key)
  } catch (_: Exception) {
    null
  }

  override fun putString(key: String, value: String) {
    try {
      localStorage.setItem(key, value)
    } catch (_: Exception) {
    }
  }
}
