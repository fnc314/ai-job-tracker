package dev.fnc314.aijobtracker.frontend.features.scrape.module

import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.core.navigation.ScrapePostingId
import dev.fnc314.aijobtracker.frontend.features.scrape.data.repository.createScrapeRepository
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.repository.ScrapeRepository
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.ArchiveScrapeSessionUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.GetScrapePortalOptionsUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.GetScrapeSessionsUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.GetSessionPostingsUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.LaunchScrapeUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.RankPostingUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.UpdatePostingStatusUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeHistoryRoute
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeHistoryScreen
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeHistoryViewModel
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeRoute
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeScreen
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeSessionSelector
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

/** Top-level Koin module assembling data, domain, and UI layers for scrape triage. */
@OptIn(KoinExperimentalAPI::class)
public val scrapeModule: Module = module {
  single<ScrapeRepository> { createScrapeRepository(get()) }

  factory<GetScrapePortalOptionsUseCase> {
    GetScrapePortalOptionsUseCase { get<ScrapeRepository>().getPortalOptions() }
  }
  factory<GetScrapeSessionsUseCase> {
    GetScrapeSessionsUseCase { get<ScrapeRepository>().getSessions() }
  }
  factory<GetSessionPostingsUseCase> {
    GetSessionPostingsUseCase { sessionId -> get<ScrapeRepository>().getPostings(sessionId) }
  }
  factory<LaunchScrapeUseCase> {
    LaunchScrapeUseCase { config, onProgress -> get<ScrapeRepository>().launch(config, onProgress) }
  }
  factory<ArchiveScrapeSessionUseCase> {
    ArchiveScrapeSessionUseCase { sessionId -> get<ScrapeRepository>().archive(sessionId) }
  }
  factory<UpdatePostingStatusUseCase> {
    UpdatePostingStatusUseCase { postingId, status ->
      get<ScrapeRepository>().updatePostingStatus(postingId, status)
    }
  }
  factory<RankPostingUseCase> {
    RankPostingUseCase { postingId -> get<ScrapeRepository>().rankPosting(postingId) }
  }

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
      viewModel = koinViewModel(),
    )
  }

  navigation<ScrapeHistoryRoute> {
    val navigator = LocalAppNavigator.current
    val selector: ScrapeSessionSelector = koinInject()
    ScrapeHistoryScreen(
      viewModel = koinViewModel(),
      onSelectSession = { sessionId ->
        selector.select(sessionId)
        navigator.popBackStack()
      },
    )
  }
}
