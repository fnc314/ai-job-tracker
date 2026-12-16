package dev.fnc314.aijobtracker.frontend.features.scraperesult.module

import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import dev.fnc314.aijobtracker.frontend.features.scraperesult.data.repository.createScrapeResultRepository
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.repository.ScrapeResultRepository
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.usecase.GetScrapePostingDetailUseCase
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.usecase.RankScrapePostingUseCase
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.usecase.UpdateScrapePostingStatusUseCase
import dev.fnc314.aijobtracker.frontend.features.scraperesult.ui.ScrapeResultRoute
import dev.fnc314.aijobtracker.frontend.features.scraperesult.ui.ScrapeResultScreen
import dev.fnc314.aijobtracker.frontend.features.scraperesult.ui.ScrapeResultViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

/** Top-level Koin module assembling data, domain, and UI layers for posting investigation. */
@OptIn(KoinExperimentalAPI::class)
public val scrapeResultModule: Module = module {
  single<ScrapeResultRepository> { createScrapeResultRepository(get()) }

  factory<GetScrapePostingDetailUseCase> {
    GetScrapePostingDetailUseCase { postingId -> get<ScrapeResultRepository>().getPostingDetail(postingId) }
  }
  factory<RankScrapePostingUseCase> {
    RankScrapePostingUseCase { postingId -> get<ScrapeResultRepository>().rankPosting(postingId) }
  }
  factory<UpdateScrapePostingStatusUseCase> {
    UpdateScrapePostingStatusUseCase { postingId, status: ScrapedPostingStatus ->
      get<ScrapeResultRepository>().updatePostingStatus(postingId, status)
    }
  }

  viewModel { parameters ->
    ScrapeResultViewModel(
      postingId = parameters.get(),
      getDetail = get(),
      rankPosting = get(),
      updateStatus = get(),
    )
  }

  navigation<ScrapeResultRoute> { route ->
    val navigator = LocalAppNavigator.current
    val viewModel = koinViewModel<ScrapeResultViewModel>(parameters = { parametersOf(route.postingId) })
    ScrapeResultScreen(
      state = viewModel.uiState,
      onRank = viewModel::rank,
      onIgnore = viewModel::ignore,
      onApply = { detail ->
        navigator.navigateToApply(
          initialUrl = detail.url,
          initialCompany = detail.employer,
          initialRole = detail.role,
          initialDescription = detail.description,
        )
      },
    )
  }
}
