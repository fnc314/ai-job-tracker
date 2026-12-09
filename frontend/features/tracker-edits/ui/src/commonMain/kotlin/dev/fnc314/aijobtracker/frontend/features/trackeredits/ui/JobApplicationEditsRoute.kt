package dev.fnc314.aijobtracker.frontend.features.trackeredits.ui

import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.features_tracker_edits_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_tracker_edits_ui.generated.resources.edits_route_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource

/**
 * Navigation destination route for the proposed edits review dashboard.
 */
@Serializable
public data object JobApplicationEditsRoute : JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.edits_route_title

  @Transient
  override val toolbarConfig: ToolbarConfig = ToolbarConfig.Detail
}
