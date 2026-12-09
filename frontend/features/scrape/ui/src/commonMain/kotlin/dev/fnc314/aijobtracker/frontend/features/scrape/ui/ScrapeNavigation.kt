package dev.fnc314.aijobtracker.frontend.features.scrape.ui

import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.features_scrape_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_scrape_ui.generated.resources.scrape_history_title
import dev.fnc314.aijobtracker.frontend.features_scrape_ui.generated.resources.scrape_route_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource

/** Navigation destination for the top-level scrape feed. */
@Serializable
public data object ScrapeRoute : JobApplicationsTrackerNavKey {
  /** Localized title displayed by the application scaffold. */
  @Transient
  override val titleRes: StringResource = Res.string.scrape_route_title

  /** Toolbar configuration for the Scrape top-level destination. */
  @Transient
  override val toolbarConfig: ToolbarConfig = ToolbarConfig.TopLevelWithCustomActions
}

/** Full-page history destination for prior scrape sessions. */
@Serializable
public data object ScrapeHistoryRoute : JobApplicationsTrackerNavKey {
  /** Localized title displayed by the application scaffold. */
  @Transient
  override val titleRes: StringResource = Res.string.scrape_history_title

  /** Toolbar configuration for the history destination. */
  @Transient
  override val toolbarConfig: ToolbarConfig = ToolbarConfig.DetailWithCustomActions
}
