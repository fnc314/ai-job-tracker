package dev.fnc314.aijobtracker.frontend.core.data.settings

import dev.fnc314.aijobtracker.frontend.core.data.sync.defaultBackgroundSyncIntervalMinutes
import dev.fnc314.aijobtracker.frontend.core.navigation.NavBackStackBehavior
import kotlinx.serialization.Serializable

/**
 * Display theme modes configuring light, dark, or system-following appearances.
 */
@Serializable
public enum class UiMode {
  /** Follows the host operating system's light or dark mode setting. */
  SYSTEM,

  /** Forces light mode theme across all screens. */
  LIGHT,

  /** Forces dark mode theme across all screens. */
  DARK,
}

/**
 * Selectable application icon variants across all supported platforms.
 */
@Serializable
public enum class AppIconVariant {
  /** Default charcoal monogram on warm ivory background. */
  ORIGINAL,

  /** Red monogram on solid black background. */
  RED_ON_BLACK,

  /** Warm ivory monogram on solid charcoal background. */
  INVERTED_ORIGINAL,

  /** Inverted red monogram variant. */
  INVERTED_RED,

  /** Rainbow field background with solid monogram letters. */
  PRIDE_RAINBOW_FIELD,

  /** Solid charcoal background with rainbow-gradient monogram letters. */
  PRIDE_RAINBOW_LETTERS,

  /** Monotone tintable monogram variant. */
  MONOTONE_TINTABLE,
}

/**
 * User application preferences governing visual themes, column visibility, and rendering options.
 *
 * @property showDate Whether to display submission and activity dates in list rows.
 * @property showCompany Whether to display company names in compact list rows.
 * @property showStatus Whether to render the status badge in list cards.
 * @property showFit Whether to render the fit rating badge in list cards.
 * @property showRole Whether to display the role title in list cards.
 * @property uiMode Selected theme appearance mode [UiMode]. Defaults to [UiMode.SYSTEM].
 * @property dynamicColor Whether to enable Android 12+ wallpaper dynamic color extraction.
 * @property seedColorHex Canonical theme seed color hexadecimal string (default: `"#2F5597"`).
 * @property enableInAppTextViewer Whether to render Markdown and text notes inline inside the UI on mobile.
 * @property renderMarkdownInternally Backwards-compatible alias for [enableInAppTextViewer].
 * @property enableKmpInspector Whether to enable the diagnostic KMP Inspector overlay.
 * @property swipeRightToApprove Whether swiping right approves staged proposals.
 * @property backgroundSyncEnabled Whether periodic background cache synchronization is enabled.
 * @property backgroundSyncIntervalMinutes Interval in minutes between periodic background sync runs.
 * @property appIconVariant Selected application icon variant.
 * @property navBackStackBehavior Strategy controlling top-level destination back-stack behavior.
 * @property userOverriddenKeys Set of Remote Config-backed preference keys explicitly overridden by the user.
 * @see UiMode
 */
@Serializable
public data class AppSettings(
  public val showDate: Boolean = true,
  public val showCompany: Boolean = true,
  public val showStatus: Boolean = true,
  public val showFit: Boolean = true,
  public val showRole: Boolean = true,
  public val uiMode: UiMode = UiMode.SYSTEM,
  public val dynamicColor: Boolean = false,
  public val seedColorHex: String = "#2F5597",
  public val enableInAppTextViewer: Boolean = false,
  public val renderMarkdownInternally: Boolean = false,
  public val enableKmpInspector: Boolean = false,
  public val swipeRightToApprove: Boolean = true,
  public val backgroundSyncEnabled: Boolean = true,
  public val backgroundSyncIntervalMinutes: Int = defaultBackgroundSyncIntervalMinutes(),
  public val appIconVariant: AppIconVariant = AppIconVariant.ORIGINAL,
  public val navBackStackBehavior: NavBackStackBehavior = NavBackStackBehavior.DEDUPLICATE,
  public val userOverriddenKeys: Set<String> = emptySet(),
) {
  /**
   * Resolves whether the active theme should be dark given the host platform's current dark state.
   *
   * @param systemInDarkTheme True if the operating system reports active dark mode.
   * @return True if dark theme should be rendered.
   */
  public fun isDark(systemInDarkTheme: Boolean): Boolean = when (uiMode) {
    UiMode.SYSTEM -> systemInDarkTheme
    UiMode.LIGHT -> false
    UiMode.DARK -> true
  }

  /**
   * Convenience flag indicating if [uiMode] is explicitly set to [UiMode.DARK].
   */
  public val darkTheme: Boolean
    get() = uiMode == UiMode.DARK

  /** Constants governing supported settings options. */
  public companion object {
    /** Supported background sync intervals in minutes selectable in Settings. */
    public val SUPPORTED_SYNC_INTERVAL_MINUTES: List<Int> = listOf(15, 30, 60, 120)

    /** Override key for [navBackStackBehavior]. */
    public const val KEY_NAV_BACK_STACK_BEHAVIOR: String = "nav_back_stack_behavior"

    /** Override key for [seedColorHex]. */
    public const val KEY_THEME_SEED_COLOR_HEX: String = "theme_seed_color_hex"

    /** Override key for [appIconVariant]. */
    public const val KEY_APP_ICON_VARIANT: String = "app_icon_variant"
  }
}
