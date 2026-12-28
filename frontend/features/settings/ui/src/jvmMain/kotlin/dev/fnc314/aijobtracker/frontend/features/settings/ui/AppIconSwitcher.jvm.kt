package dev.fnc314.aijobtracker.frontend.features.settings.ui

import dev.fnc314.aijobtracker.frontend.core.data.settings.AppIconVariant
import java.awt.Taskbar
import javax.imageio.ImageIO

/**
 * Desktop JVM implementation of [AppIconSwitcher] updating the OS Dock/Taskbar icon.
 */
public actual object AppIconSwitcher {
  private fun resourcePath(variant: AppIconVariant): String = when (variant) {
    AppIconVariant.ORIGINAL -> "/icons/app_icon_original.png"
    AppIconVariant.RED_ON_BLACK -> "/icons/app_icon_red_on_black.png"
    AppIconVariant.INVERTED_ORIGINAL -> "/icons/app_icon_inverted_original.png"
    AppIconVariant.INVERTED_RED -> "/icons/app_icon_inverted_red.png"
    AppIconVariant.PRIDE_RAINBOW_FIELD -> "/icons/app_icon_pride_rainbow_field.png"
    AppIconVariant.PRIDE_RAINBOW_LETTERS -> "/icons/app_icon_pride_rainbow_letters.png"
    AppIconVariant.MONOTONE_TINTABLE -> "/icons/app_icon_monotone_tintable.png"
  }

  /**
   * Updates the JVM Dock/Taskbar icon image to match [variant] when supported by the OS.
   *
   * @param variant The selected [AppIconVariant] to activate.
   */
  public actual fun applyIcon(variant: AppIconVariant) {
    if (!Taskbar.isTaskbarSupported()) return
    val taskbar = Taskbar.getTaskbar()
    if (!taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) return
    val stream = AppIconSwitcher::class.java.getResourceAsStream(resourcePath(variant)) ?: return
    val image = stream.use { ImageIO.read(it) } ?: return
    taskbar.iconImage = image
  }
}
