package dev.fnc314.aijobtracker.frontend.core.navigation

import org.jetbrains.compose.resources.StringResource
import androidx.navigation3.runtime.NavKey as AndroidxNavKey

/**
 * App-wide route contract extending Navigation 3 [AndroidxNavKey] for destination routes.
 *
 * Each route owns its [titleRes] and [toolbarConfig] as the single source of truth so
 * `AppScaffold` renders the title, navigation icon, action buttons, navigation chrome,
 * and custom action slots directly from the active route on the back stack.
 *
 * @property titleRes String resource for the top-bar title.
 * @property toolbarConfig Toolbar and navigation-chrome configuration owned by this destination.
 */
public interface JobApplicationsTrackerNavKey : AndroidxNavKey {
  /** Localized title string resource displayed in the top bar. */
  public val titleRes: StringResource

  /** Toolbar and navigation-chrome configuration owned by this destination. */
  public val toolbarConfig: ToolbarConfig get() = ToolbarConfig.Default
}
