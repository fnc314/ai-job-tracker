package dev.fnc314.aijobtracker.frontend.features.settings.ui

import android.content.ComponentName
import android.content.pm.PackageManager
import dev.fnc314.aijobtracker.frontend.core.data.ApplicationContextHolder
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppIconVariant

/**
 * Android implementation of [AppIconSwitcher] toggling launcher `<activity-alias>` components.
 */
public actual object AppIconSwitcher {
  private const val ALIAS_PACKAGE = "dev.fnc314.aijobtracker.frontend.apps.android"

  private fun aliasClassName(variant: AppIconVariant): String = when (variant) {
    AppIconVariant.ORIGINAL -> "$ALIAS_PACKAGE.MainActivityOriginal"
    AppIconVariant.RED_ON_BLACK -> "$ALIAS_PACKAGE.MainActivityRedOnBlack"
    AppIconVariant.INVERTED_ORIGINAL -> "$ALIAS_PACKAGE.MainActivityInvertedOriginal"
    AppIconVariant.INVERTED_RED -> "$ALIAS_PACKAGE.MainActivityInvertedRed"
    AppIconVariant.PRIDE_RAINBOW_FIELD -> "$ALIAS_PACKAGE.MainActivityPrideRainbowField"
    AppIconVariant.PRIDE_RAINBOW_LETTERS -> "$ALIAS_PACKAGE.MainActivityPrideRainbowLetters"
    AppIconVariant.MONOTONE_TINTABLE -> "$ALIAS_PACKAGE.MainActivityMonotoneTintable"
  }

  /**
   * Enables the `<activity-alias>` for [variant] and disables all other aliases.
   *
   * @param variant The selected [AppIconVariant] to activate.
   */
  public actual fun applyIcon(variant: AppIconVariant) {
    val context = ApplicationContextHolder.application ?: return
    val pm = context.packageManager
    val selectedClass = aliasClassName(variant)
    AppIconVariant.entries.forEach { entry ->
      val component = ComponentName(context.packageName, aliasClassName(entry))
      val state = if (aliasClassName(entry) == selectedClass) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
      } else {
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED
      }
      pm.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
    }
  }
}
