package dev.fnc314.aijobtracker.frontend.features.signin.ui

import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.features_sign_in_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_sign_in_ui.generated.resources.sign_in_route_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource

/**
 * Navigation destination route for authentication and sign in.
 */
@Serializable
public data object SignInRoute : JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.sign_in_route_title

  @Transient
  override val toolbarConfig: ToolbarConfig = ToolbarConfig.Bare
}
