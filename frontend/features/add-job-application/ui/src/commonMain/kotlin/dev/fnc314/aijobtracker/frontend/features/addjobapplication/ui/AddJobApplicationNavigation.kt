package dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui

import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.features_add_job_application_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_add_job_application_ui.generated.resources.add_app_route_title
import dev.fnc314.aijobtracker.frontend.features_add_job_application_ui.generated.resources.add_lead_route_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource

/**
 * Navigation destination route for creating a formal job application entry.
 */
@Serializable
public data object JobApplicationAddApplicationRoute : JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.add_app_route_title

  @Transient
  override val toolbarConfig: ToolbarConfig = ToolbarConfig.Detail
}

/**
 * Navigation destination route for recording an early-stage prospective lead.
 */
@Serializable
public data object JobApplicationAddLeadRoute : JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.add_lead_route_title

  @Transient
  override val toolbarConfig: ToolbarConfig = ToolbarConfig.Detail
}
