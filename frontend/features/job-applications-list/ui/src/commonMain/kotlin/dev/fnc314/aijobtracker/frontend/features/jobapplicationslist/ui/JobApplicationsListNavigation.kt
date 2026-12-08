package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui

import androidx.compose.runtime.collectAsState
import androidx.navigation3.runtime.EntryProviderScope
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettingsRepository
import dev.fnc314.aijobtracker.frontend.core.navigation.ApplicationId
import dev.fnc314.aijobtracker.frontend.core.navigation.FeatureEntryRegistry
import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarRegistrar
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarRegistry
import dev.fnc314.aijobtracker.frontend.core.navigation.TopBarActions
import dev.fnc314.aijobtracker.frontend.core.navigation.TopLevelDestination
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.JobApplicationAddApplicationRoute
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.JobApplicationAddLeadRoute
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_route_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import androidx.navigation3.runtime.NavKey as PlatformNavKey

/**
 * Navigation destination route for the job applications list directory.
 */
@Serializable
public data object JobApplicationListRoute : JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.list_route_title

  @Transient
  override val topBarActions: TopBarActions = TopBarActions.TopLevel
}

/**
 * Navigation entry registry providing routes for the job applications list feature.
 */
public class JobApplicationsEntryRegistry :
  FeatureEntryRegistry,
  ToolbarRegistrar {
  override fun invoke(registry: ToolbarRegistry) {
    registry.register(
      JobApplicationListRoute::class,
      ToolbarConfig(
        title = { dest -> stringResource(dest.titleRes) },
        showBackButton = false,
        showSettingsIcon = true,
        showNavigationChrome = true,
      ),
    )
  }

  override operator fun invoke(scope: EntryProviderScope<PlatformNavKey>) {
    scope.entry<JobApplicationListRoute> {
      val navigator = LocalAppNavigator.current
      val settingsRepository = koinInject<AppSettingsRepository>()
      val settings = settingsRepository.settings.collectAsState().value
      JobApplicationsListScreen(
        onApplicationClick = { id ->
          navigator.navigateToApplicationDetails(ApplicationId(id))
        },
        onAddApplicationClick = {
          navigator.navigate(JobApplicationAddApplicationRoute)
        },
        onAddLeadClick = {
          navigator.navigate(JobApplicationAddLeadRoute)
        },
        onEditsClick = {
          navigator.navigateTo(TopLevelDestination.Apply)
        },
        onSettingsClick = {
          navigator.navigateToSettings()
        },
        settings = settings,
        onSettingsChange = { settingsRepository.updateSettings(it) },
      )
    }
  }
}
