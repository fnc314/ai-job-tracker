package dev.fnc314.aijobtracker.frontend.core.navigation

/**
 * Immutable toolbar and navigation-chrome configuration owned by a [JobApplicationsTrackerNavKey]
 * destination and read directly by `AppScaffold`.
 *
 * @property showBackButton Whether to render the back arrow in the navigation icon slot.
 * @property showSettingsIcon Whether to render the settings gear icon in the top-bar actions.
 * @property showNavigationChrome Whether to display top-level navigation chrome (bottom bar / rail).
 * @property supportsCustomActions Whether this destination contributes dynamic screen-level
 *   actions via [LocalTopBarActionsSlot].
 */
public data class ToolbarConfig(
  /** Whether to render the back arrow in the navigation icon slot. */
  public val showBackButton: Boolean = true,
  /** Whether to render the settings gear icon in the top-bar actions. */
  public val showSettingsIcon: Boolean = false,
  /** Whether to display top-level navigation chrome (bottom bar / rail). */
  public val showNavigationChrome: Boolean = false,
  /** Whether this destination contributes dynamic screen-level actions via [LocalTopBarActionsSlot]. */
  public val supportsCustomActions: Boolean = false,
) {
  /** Standard preset toolbar configurations for common destination patterns. */
  public companion object {
    /** Default fallback configuration (back button only, no navigation chrome). */
    public val Default: ToolbarConfig = ToolbarConfig()

    /** Bare destination (e.g., sign-in): no back button, settings icon, or navigation chrome. */
    public val Bare: ToolbarConfig = ToolbarConfig(showBackButton = false)

    /** Top-level destination: no back button, settings icon, and top-level navigation chrome. */
    public val TopLevel: ToolbarConfig = ToolbarConfig(
      showBackButton = false,
      showSettingsIcon = true,
      showNavigationChrome = true,
    )

    /** Top-level destination with dynamic screen-provided top-bar actions. */
    public val TopLevelWithCustomActions: ToolbarConfig = ToolbarConfig(
      showBackButton = false,
      showSettingsIcon = true,
      showNavigationChrome = true,
      supportsCustomActions = true,
    )

    /** Secondary / detail destination: back button only, no settings icon or navigation chrome. */
    public val Detail: ToolbarConfig = ToolbarConfig(showBackButton = true)

    /** Secondary / detail destination with dynamic screen-provided top-bar actions. */
    public val DetailWithCustomActions: ToolbarConfig = ToolbarConfig(
      showBackButton = true,
      supportsCustomActions = true,
    )
  }
}
