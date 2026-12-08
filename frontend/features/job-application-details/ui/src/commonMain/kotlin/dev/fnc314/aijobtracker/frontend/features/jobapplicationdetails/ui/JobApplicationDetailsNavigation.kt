package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui

import androidx.compose.runtime.collectAsState
import androidx.navigation3.runtime.EntryProviderScope
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettingsRepository
import dev.fnc314.aijobtracker.frontend.core.navigation.FeatureEntryRegistry
import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarRegistrar
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarRegistry
import dev.fnc314.aijobtracker.frontend.core.navigation.TopBarActions
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_events_timeline_route_title
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_route_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource
import org.koin.compose.koinInject
import androidx.navigation3.runtime.NavKey as PlatformNavKey

/**
 * Navigation destination route for viewing detailed information about a specific job application.
 *
 * @property applicationId Unique Firestore identifier of the job application (minimal input).
 */
@Serializable
public data class JobApplicationDetailRoute(public val applicationId: String) : JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.detail_route_title

  @Transient
  override val topBarActions: TopBarActions = TopBarActions.Detail
}

/**
 * Navigation destination route for viewing the full JetLime events timeline of a job application.
 *
 * @property applicationId Unique Firestore identifier of the job application.
 */
@Serializable
public data class JobApplicationEventsRoute(public val applicationId: String) : JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.detail_events_timeline_route_title

  @Transient
  override val topBarActions: TopBarActions = TopBarActions.None
}

/**
 * Navigation entry registry providing routes for the job application details feature.
 */
public class JobApplicationDetailsEntryRegistry :
  FeatureEntryRegistry,
  ToolbarRegistrar {
  override fun invoke(registry: ToolbarRegistry) {
    registry.registerRoute(JobApplicationDetailRoute::class)
  }

  override operator fun invoke(scope: EntryProviderScope<PlatformNavKey>) {
    scope.entry<JobApplicationDetailRoute> { key ->
      val navigator = LocalAppNavigator.current
      val settingsRepository = koinInject<AppSettingsRepository>()
      val settings = settingsRepository.settings.collectAsState().value
      JobApplicationDetailsScreen(
        applicationId = key.applicationId,
        onNavigateBack = navigator::popBackStack,
        onShowEvents = { navigator.navigate(JobApplicationEventsRoute(key.applicationId)) },
        settings = settings,
      )
    }
    scope.entry<JobApplicationEventsRoute> { key ->
      JobApplicationEventsScreen(
        applicationId = key.applicationId,
      )
    }
  }
}
