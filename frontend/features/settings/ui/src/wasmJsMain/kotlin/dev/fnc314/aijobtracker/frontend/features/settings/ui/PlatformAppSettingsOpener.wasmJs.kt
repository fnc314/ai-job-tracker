package dev.fnc314.aijobtracker.frontend.features.settings.ui

public actual class PlatformAppSettingsOpener actual constructor() {
  public actual fun openAppSettings() {
    // No-op on WasmJS browser target; system app settings are unavailable.
  }
}
