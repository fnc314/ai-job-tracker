package dev.fnc314.aijobtracker.frontend.features.companieslist.ui

import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.features_companies_list_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_companies_list_ui.generated.resources.companies_route_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource

/**
 * Navigation destination route for the companies list directory.
 */
@Serializable
public data object JobApplicationCompaniesRoute : JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.companies_route_title

  @Transient
  override val toolbarConfig: ToolbarConfig = ToolbarConfig.TopLevel
}
