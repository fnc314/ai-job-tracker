package dev.fnc314.aijobtracker.frontend.core.remoteconfig

/**
 * Canonical Firebase Remote Config parameter keys shared across all platforms.
 */
public object RemoteConfigKeys {
  /** Key for default [dev.fnc314.aijobtracker.frontend.core.navigation.NavBackStackBehavior]. */
  public const val NAV_BACK_STACK_BEHAVIOR: String = "nav_back_stack_behavior"

  /** Key for default Material 3 theme seed color hexadecimal string. */
  public const val THEME_SEED_COLOR_HEX: String = "theme_seed_color_hex"

  /** Key for default [dev.fnc314.aijobtracker.frontend.core.data.settings.AppIconVariant]. */
  public const val APP_ICON_VARIANT: String = "app_icon_variant"

  /** Key for default `/scrape` scoring weights JSON payload. */
  public const val SCRAPE_SCORING_WEIGHTS: String = "scrape_scoring_weights"
}
