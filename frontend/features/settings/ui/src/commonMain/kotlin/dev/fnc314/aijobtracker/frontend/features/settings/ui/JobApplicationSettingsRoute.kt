package dev.fnc314.aijobtracker.frontend.features.settings.ui

import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_settings_ui.generated.resources.settings_route_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource

/**
 * Navigation destination route for the application settings screen.
 */
@Serializable
public data object JobApplicationSettingsRoute : JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.settings_route_title

  @Transient
  override val toolbarConfig: ToolbarConfig = ToolbarConfig.Detail
}
