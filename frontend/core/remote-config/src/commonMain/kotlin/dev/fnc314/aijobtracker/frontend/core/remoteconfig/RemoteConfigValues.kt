package dev.fnc314.aijobtracker.frontend.core.remoteconfig

import dev.fnc314.aijobtracker.frontend.core.data.settings.AppIconVariant
import dev.fnc314.aijobtracker.frontend.core.navigation.NavBackStackBehavior
import kotlinx.serialization.Serializable

/**
 * Typed snapshot of Firebase Remote Config defaults resolved for the application.
 *
 * @property navBackStackBehavior Default top-level navigation back-stack behavior.
 * @property themeSeedColorHex Default Material 3 theme seed color hexadecimal string.
 * @property appIconVariant Default application icon variant.
 * @property scrapeScoringWeightsJson Raw JSON string for default `/scrape` scoring weights, or `null` if unset.
 */
@Serializable
public data class RemoteConfigValues(
  public val navBackStackBehavior: NavBackStackBehavior = NavBackStackBehavior.DEDUPLICATE,
  public val themeSeedColorHex: String = DEFAULT_THEME_SEED_COLOR_HEX,
  public val appIconVariant: AppIconVariant = AppIconVariant.ORIGINAL,
  public val scrapeScoringWeightsJson: String? = null,
) {
  /** Default constants for [RemoteConfigValues]. */
  public companion object {
    /** Default Material 3 theme seed color hex string. */
    public const val DEFAULT_THEME_SEED_COLOR_HEX: String = "#2F5597"

    /** Built-in fallback [RemoteConfigValues] when remote config is unavailable. */
    public val DEFAULT: RemoteConfigValues = RemoteConfigValues()
  }
}
