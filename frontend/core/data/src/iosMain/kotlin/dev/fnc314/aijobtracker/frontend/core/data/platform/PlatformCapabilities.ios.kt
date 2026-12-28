package dev.fnc314.aijobtracker.frontend.core.data.platform

/** Actual platform implementation of [PlatformCapabilities] for iOS. */
public actual object PlatformCapabilities {
  public actual val supportsInAppTextViewerToggle: Boolean = true
  public actual val supportsPushNotifications: Boolean = false
  public actual val supportsAppIconSwitching: Boolean = true
}
