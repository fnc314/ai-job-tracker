package dev.fnc314.aijobtracker.frontend.core.data.platform

/** Actual platform implementation of [PlatformCapabilities] for Android. */
public actual object PlatformCapabilities {
  public actual val supportsInAppTextViewerToggle: Boolean = true
  public actual val supportsPushNotifications: Boolean = true
  public actual val supportsAppIconSwitching: Boolean = true
}
