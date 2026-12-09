package dev.fnc314.aijobtracker.frontend.features.scrape.ui.di

import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.core.navigation.ScrapePostingId
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeHistoryRoute
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeHistoryScreen
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeHistoryViewModel
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeRoute
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeScreen
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeSessionSelector
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeViewModel
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

/** Koin bindings for scrape screens, view models, and Navigation 3 entries. */
@OptIn(KoinExperimentalAPI::class)
public val scrapeUiModule: Module = module {
  single<ScrapeSessionSelector>()
  viewModel<ScrapeViewModel>()
  viewModel<ScrapeHistoryViewModel>()
  navigation<ScrapeRoute> {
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
  navigation<ScrapeHistoryRoute> {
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
