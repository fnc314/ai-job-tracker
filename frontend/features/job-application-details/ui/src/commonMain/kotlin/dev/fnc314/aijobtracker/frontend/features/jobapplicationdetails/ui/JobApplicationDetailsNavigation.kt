package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui

import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_events_timeline_route_title
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.detail_route_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource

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
  override val toolbarConfig: ToolbarConfig = ToolbarConfig.Detail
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
  override val toolbarConfig: ToolbarConfig = ToolbarConfig.Detail
}
