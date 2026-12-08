package dev.fnc314.aijobtracker.frontend.features.scrape.ui

import androidx.navigation3.runtime.EntryProviderScope
import dev.fnc314.aijobtracker.frontend.core.navigation.FeatureEntryRegistry
import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.core.navigation.ScrapePostingId
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarRegistrar
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarRegistry
import dev.fnc314.aijobtracker.frontend.core.navigation.TopBarActions
import dev.fnc314.aijobtracker.frontend.core.navigation.TopLevelDestination
import dev.fnc314.aijobtracker.frontend.features_scrape_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_scrape_ui.generated.resources.scrape_history_title
import dev.fnc314.aijobtracker.frontend.features_scrape_ui.generated.resources.scrape_route_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import androidx.navigation3.runtime.NavKey as PlatformNavKey

/** Navigation destination for the top-level scrape feed. */
@Serializable
public data object ScrapeRoute : JobApplicationsTrackerNavKey {
  /** Localized title displayed by the application scaffold. */
  @Transient
  override val titleRes: StringResource = Res.string.scrape_route_title

  /** Toolbar configuration for the Scrape top-level destination. */
  @Transient
  override val topBarActions: TopBarActions = TopBarActions.TopLevelWithCustomActions
}

/** Full-page history destination for prior scrape sessions. */
@Serializable
public data object ScrapeHistoryRoute : JobApplicationsTrackerNavKey {
  /** Localized title displayed by the application scaffold. */
  @Transient
  override val titleRes: StringResource = Res.string.scrape_history_title

  /** Toolbar configuration for the history destination. */
  @Transient
  override val topBarActions: TopBarActions = TopBarActions.DetailWithCustomActions
}

/** Registers the scrape feed and session history navigation entries. */
public class ScrapeEntryRegistry :
  FeatureEntryRegistry,
  ToolbarRegistrar {
  /** Registers scrape and scrape-history toolbar configurations into [registry]. */
  override fun invoke(registry: ToolbarRegistry) {
    registry.register(
      ScrapeRoute::class,
      ToolbarConfig(
        title = { dest -> stringResource(dest.titleRes) },
        showBackButton = false,
        showSettingsIcon = true,
        showNavigationChrome = true,
        supportsCustomActions = true,
      ),
    )
    registry.register(
      ScrapeHistoryRoute::class,
      ToolbarConfig(
        title = { dest -> stringResource(dest.titleRes) },
        showBackButton = true,
        supportsCustomActions = true,
      ),
    )
  }

  /** Adds the scrape feed and history routes to the root entry provider. */
  override operator fun invoke(scope: EntryProviderScope<PlatformNavKey>) {
    scope.entry<ScrapeRoute> {
      val navigator = LocalAppNavigator.current
      ScrapeScreen(
        onOpenHistory = navigator::navigateToScrapeHistory,
        onInvestigate = { postingId -> navigator.navigateToScrapeResult(ScrapePostingId(postingId)) },
        onApply = { posting ->
          navigator.navigateToApply(
            initialUrl = posting.url,
            initialCompany = posting.employer,
            initialRole = posting.role,
            initialDescription = posting.description,
          )
        },
      )
    }
    scope.entry<ScrapeHistoryRoute> {
      val navigator = LocalAppNavigator.current
      val selector: ScrapeSessionSelector = koinInject()
      ScrapeHistoryScreen(
        onSelectSession = { sessionId ->
          selector.select(sessionId)
          navigator.popBackStack()
        },
      )
    }
  }
}
