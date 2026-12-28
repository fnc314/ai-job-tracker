package dev.fnc314.aijobtracker.frontend.features.settings.ui

import dev.fnc314.aijobtracker.frontend.core.data.settings.AppIconVariant

/**
 * Multiplatform launcher/window/tab icon switcher applying the selected [AppIconVariant].
 */
public expect object AppIconSwitcher {
  /**
   * Applies [variant] as the active application icon on the current platform.
   *
   * @param variant The selected [AppIconVariant] to activate.
   */
  public fun applyIcon(variant: AppIconVariant)
}
