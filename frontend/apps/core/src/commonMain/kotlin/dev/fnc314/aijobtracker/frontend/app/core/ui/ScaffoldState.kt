package dev.fnc314.aijobtracker.frontend.app.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.Navigator
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.core.navigation.TopBarActionsSlot
import dev.fnc314.aijobtracker.frontend.core.navigation.TopBarTitleSummarySlot

/**
 * Resolved scaffold presentation state produced by [rememberScaffoldManager] for [AppScaffold].
 *
 * @property destination Current active navigation destination, if any.
 * @property config Resolved [ToolbarConfig] owned by [destination].
 * @property showNavigationChrome Whether top-level navigation chrome should be shown.
 * @property childActionsSlot Slot for dynamic screen-level top-bar actions.
 * @property titleSummarySlot Slot for dynamic top-bar title summary dropdown content.
 * @property isTitleDropdownExpanded Whether the title summary dropdown is currently expanded.
 * @property onToggleTitleDropdown Callback to toggle [isTitleDropdownExpanded].
 * @property onDismissTitleDropdown Callback to dismiss the title summary dropdown.
 */
internal class ScaffoldState(
  /** Current active navigation destination, if any. */
  internal val destination: JobApplicationsTrackerNavKey?,
  /** Resolved [ToolbarConfig] owned by [destination]. */
  internal val config: ToolbarConfig,
  /** Whether top-level navigation chrome should be shown. */
  internal val showNavigationChrome: Boolean,
  /** Slot for dynamic screen-level top-bar actions. */
  internal val childActionsSlot: TopBarActionsSlot,
  /** Slot for dynamic top-bar title summary dropdown content. */
  internal val titleSummarySlot: TopBarTitleSummarySlot,
  isTitleDropdownExpanded: Boolean,
  /** Callback to toggle [isTitleDropdownExpanded]. */
  internal val onToggleTitleDropdown: () -> Unit,
  /** Callback to dismiss the title summary dropdown. */
  internal val onDismissTitleDropdown: () -> Unit,
) {
  /** Whether the title summary dropdown is currently expanded. */
  internal var isTitleDropdownExpanded: Boolean = isTitleDropdownExpanded
    private set
}

/**
 * Observes [navigator] destination changes, reads the route-owned [ToolbarConfig] from the active
 * [JobApplicationsTrackerNavKey], resets dynamic toolbar slots on navigation, and returns
 * [ScaffoldState].
 */
@Composable
internal fun rememberScaffoldManager(navigator: Navigator, isAuthenticated: Boolean): ScaffoldState {
  val currentDestination = navigator.backStack.lastOrNull() as? JobApplicationsTrackerNavKey
  val config = currentDestination?.toolbarConfig ?: ToolbarConfig.Default
  val childActionsSlot = remember { TopBarActionsSlot() }
  val titleSummarySlot = remember { TopBarTitleSummarySlot() }
  var isTitleDropdownExpanded by remember { mutableStateOf(false) }

  LaunchedEffect(currentDestination) {
    if (!config.supportsCustomActions) {
      childActionsSlot.render.value = {}
    }
    titleSummarySlot.summary.value = null
    isTitleDropdownExpanded = false
  }

  return ScaffoldState(
    destination = currentDestination,
    config = config,
    showNavigationChrome = isAuthenticated && config.showNavigationChrome,
    childActionsSlot = childActionsSlot,
    titleSummarySlot = titleSummarySlot,
    isTitleDropdownExpanded = isTitleDropdownExpanded,
    onToggleTitleDropdown = { isTitleDropdownExpanded = !isTitleDropdownExpanded },
    onDismissTitleDropdown = { isTitleDropdownExpanded = false },
  )
}
