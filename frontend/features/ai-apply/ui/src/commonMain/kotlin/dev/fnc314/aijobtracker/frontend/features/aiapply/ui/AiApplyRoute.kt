package dev.fnc314.aijobtracker.frontend.features.aiapply.ui

import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.features_ai_apply_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_ai_apply_ui.generated.resources.apply_assistant_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource

/**
 * Navigation destination route for the AI Apply assistant feature.
 *
 * @property initialUrl Posting URL used to prefill a scrape-to-apply handoff.
 * @property initialCompany Employer name used to prefill the Apply form.
 * @property initialRole Posting title used to prefill the Apply form.
 * @property initialDescription Posting description used to prefill the Apply form.
 */
@Serializable
public data class AiApplyRoute(
  public val initialUrl: String = "",
  public val initialCompany: String = "",
  public val initialRole: String = "",
  public val initialDescription: String = "",
) : JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.apply_assistant_title

  @Transient
  override val toolbarConfig: ToolbarConfig = ToolbarConfig.TopLevel
}
