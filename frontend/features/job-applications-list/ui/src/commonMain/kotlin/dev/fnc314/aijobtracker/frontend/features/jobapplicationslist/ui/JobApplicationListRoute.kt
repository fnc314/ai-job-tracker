package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui

import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_route_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource

/**
 * Navigation destination route for the job applications list directory.
 */
@Serializable
public data object JobApplicationListRoute : JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.list_route_title

  @Transient
  override val toolbarConfig: ToolbarConfig = ToolbarConfig.TopLevel
}
