package dev.fnc314.aijobtracker.frontend.features.settings.ui

import androidx.navigation3.runtime.EntryProviderScope
import dev.fnc314.aijobtracker.frontend.core.navigation.FeatureEntryRegistry
import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarRegistrar
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarRegistry
import dev.fnc314.aijobtracker.frontend.core.navigation.TopBarActions
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_route_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource
import androidx.navigation3.runtime.NavKey as PlatformNavKey

/**
 * Navigation destination route for the application settings screen.
 */
@Serializable
public data object JobApplicationSettingsRoute : JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.settings_route_title

  @Transient
  override val topBarActions: TopBarActions = TopBarActions.Detail
}

/**
 * Navigation entry registry providing routes for the settings feature.
 */
public class SettingsEntryRegistry :
  FeatureEntryRegistry,
  ToolbarRegistrar {
  override fun invoke(registry: ToolbarRegistry) {
    registry.registerRoute(JobApplicationSettingsRoute::class)
  }

  override operator fun invoke(scope: EntryProviderScope<PlatformNavKey>) {
    scope.entry<JobApplicationSettingsRoute> {
      val navigator = LocalAppNavigator.current
      SettingsScreen(
        onNavigateBack = navigator::popBackStack,
        onSignOut = navigator::logout,
      )
    }
  }
}
