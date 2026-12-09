package dev.fnc314.aijobtracker.frontend.features.scraperesult.ui

import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.features_scrape_result_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_scrape_result_ui.generated.resources.scrape_result_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource

/**
 * Investigation destination for one scraped posting.
 *
 * @property postingId Stable posting identifier used to hydrate the investigation details.
 */
@Serializable
public data class ScrapeResultRoute(public val postingId: String) : JobApplicationsTrackerNavKey {
  /** Localized title displayed by the application scaffold. */
  @Transient
  override val titleRes: StringResource = Res.string.scrape_result_title

  /** Toolbar configuration for the posting investigation destination. */
  @Transient
  override val toolbarConfig: ToolbarConfig = ToolbarConfig.Detail
}
