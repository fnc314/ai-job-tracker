package dev.fnc314.aijobtracker.frontend.core.navigation

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import kotlin.reflect.KClass

/**
 * Immutable toolbar and navigation-chrome configuration for a [JobApplicationsTrackerNavKey]
 * destination.
 *
 * @property matches Predicate determining whether this configuration applies to a given
 *   destination. Defaults to matching any destination.
 * @property title Composable lambda resolving the top app bar title for the destination.
 * @property showBackButton Whether to render the back arrow in the navigation icon slot.
 * @property showSettingsIcon Whether to render the settings gear icon in the top-bar actions.
 * @property showNavigationChrome Whether to display top-level navigation chrome (bottom bar / rail).
 * @property supportsCustomActions Whether this destination contributes dynamic screen-level
 *   actions via [LocalTopBarActionsSlot].
 */
public data class ToolbarConfig(
  val matches: (JobApplicationsTrackerNavKey) -> Boolean = { true },
  val title: @Composable (JobApplicationsTrackerNavKey) -> String = { "" },
  val showBackButton: Boolean = true,
  val showSettingsIcon: Boolean = false,
  val showNavigationChrome: Boolean = false,
  val supportsCustomActions: Boolean = false,
) {
  /** Default fallback configurations. */
  public companion object {
    /** Fallback configuration when no route-specific entry is registered. */
    public val Default: ToolbarConfig = ToolbarConfig()
  }
}

/**
 * Central registry mapping [JobApplicationsTrackerNavKey] route classes to their [ToolbarConfig].
 *
 * Keying by [KClass] guarantees uniqueness per route and allows direct lookup without `when`
 * blocks.
 */
public class ToolbarRegistry {
  private val entries: MutableMap<KClass<out JobApplicationsTrackerNavKey>, ToolbarConfig> =
    mutableMapOf()

  /** Registers [config] for [routeClass], replacing any previous entry for that route. */
  public fun <T : JobApplicationsTrackerNavKey> register(
    routeClass: KClass<T>,
    config: ToolbarConfig,
  ) {
    entries[routeClass] = config
  }

  /**
   * Registers a [JobApplicationsTrackerNavKey] route using its declared `titleRes` and
   * `topBarActions` properties.
   */
  public fun <T : JobApplicationsTrackerNavKey> registerRoute(
    routeClass: KClass<T>,
    showNavigationChrome: Boolean = false,
  ) {
    register(
      routeClass = routeClass,
      config =
        ToolbarConfig(
          matches = { routeClass.isInstance(it) },
          title = { dest -> stringResource(dest.titleRes) },
          showBackButton = true,
          showSettingsIcon = false,
          showNavigationChrome = showNavigationChrome,
          supportsCustomActions = false,
        ),
    )
  }

  /**
   * Resolves the [ToolbarConfig] applicable to [destination], or [ToolbarConfig.Default] if none
   * is registered or its [ToolbarConfig.matches] predicate returns `false`.
   */
  public fun resolve(destination: JobApplicationsTrackerNavKey?): ToolbarConfig {
    if (destination == null) return ToolbarConfig.Default
    val config = entries[destination::class] ?: ToolbarConfig.Default
    return if (config.matches(destination)) config else ToolbarConfig.Default
  }
}

/**
 * SAM contract implemented by feature modules to register their route [ToolbarConfig]s into
 * [ToolbarRegistry].
 */
public fun interface ToolbarRegistrar {
  /** Registers this feature's toolbar configurations into [registry]. */
  public operator fun invoke(registry: ToolbarRegistry)
}