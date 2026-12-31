package dev.fnc314.aijobtracker.frontend.features.settings.ui

import dev.fnc314.aijobtracker.frontend.core.data.settings.AppIconVariant
import platform.UIKit.UIApplication
import platform.UIKit.setAlternateIconName
import platform.UIKit.supportsAlternateIcons

/**
 * iOS implementation of [AppIconSwitcher] using `UIApplication.setAlternateIconName`.
 */
public actual object AppIconSwitcher {
  private fun alternateIconName(variant: AppIconVariant): String? = when (variant) {
    AppIconVariant.ORIGINAL -> null
    AppIconVariant.RED_ON_BLACK -> "AppIconRedOnBlack"
    AppIconVariant.INVERTED_ORIGINAL -> "AppIconInvertedOriginal"
    AppIconVariant.INVERTED_RED -> "AppIconInvertedRed"
    AppIconVariant.PRIDE_RAINBOW_FIELD -> "AppIconPrideRainbowField"
    AppIconVariant.PRIDE_RAINBOW_LETTERS -> "AppIconPrideRainbowLetters"
    AppIconVariant.MONOTONE_TINTABLE -> "AppIconMonotoneTintable"
  }

  /**
   * Requests iOS to switch to the alternate app icon for [variant].
   *
   * @param variant The selected [AppIconVariant] to activate.
   */
  public actual fun applyIcon(variant: AppIconVariant) {
    val application = UIApplication.sharedApplication
    if (!application.supportsAlternateIcons) {
      return
    }
    application.setAlternateIconName(alternateIconName(variant), completionHandler = null)
  }
}
