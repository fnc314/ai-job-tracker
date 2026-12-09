package dev.fnc314.aijobtracker.frontend.features.companydetails.ui

import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.features_company_details_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_company_details_ui.generated.resources.company_details_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource

/**
 * Navigation destination route for viewing details of an employer and its openings.
 *
 * @property companyId Canonical company slug (minimal input; ViewModel loads display data).
 */
@Serializable
public data class JobApplicationCompanyDetailsRoute(public val companyId: String) : JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.company_details_title

  @Transient
  override val toolbarConfig: ToolbarConfig = ToolbarConfig.Detail
}
