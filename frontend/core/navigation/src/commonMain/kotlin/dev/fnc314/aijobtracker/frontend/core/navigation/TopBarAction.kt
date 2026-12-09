package dev.fnc314.aijobtracker.frontend.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Wrapper holding a state-backed composable lambda that renders top-bar action buttons.
 * Using [MutableState] ensures Compose tracks changes to the render lambda and triggers
 * recomposition of the TopAppBar when child screens populate their actions.
 * Using a class instead of a bare function type avoids Kotlin compiler issues
 * with the `provides` infix operator on CompositionLocal.
 */
public class TopBarActionsSlot {
  /** State-backed composable content rendering dynamic action buttons. */
  public val render: MutableState<@Composable () -> Unit> = mutableStateOf({})
}

/**
 * CompositionLocal carrying the [TopBarActionsSlot] for child screens to populate.
 *
 * The `AppScaffold` provides this slot; child screens assign their actions composable
 * to `LocalTopBarActionsSlot.current.render` to contribute buttons to the shared TopAppBar,
 * eliminating the need for individual screens to embed their own Scaffold.
 */
public val LocalTopBarActionsSlot: ProvidableCompositionLocal<TopBarActionsSlot> =
  staticCompositionLocalOf { TopBarActionsSlot() }

/**
 * Wrapper holding an optional state-backed composable lambda that renders a screen summary
 * within the dropdown menu attached to the top app bar title.
 */
public class TopBarTitleSummarySlot {
  /** State-backed composable content rendering the summary dropdown content when expanded. */
  public val summary: MutableState<(@Composable (onDismiss: () -> Unit) -> Unit)?> =
    mutableStateOf(null)
}

/**
 * CompositionLocal carrying the [TopBarTitleSummarySlot] for child screens to populate.
 */
public val LocalTopBarTitleSummarySlot: ProvidableCompositionLocal<TopBarTitleSummarySlot> =
  staticCompositionLocalOf { TopBarTitleSummarySlot() }

