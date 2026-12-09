package dev.fnc314.aijobtracker.frontend.features.scraperesult.ui.di

import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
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

/** Koin bindings for the posting investigation screen and Navigation 3 entry. */
@OptIn(KoinExperimentalAPI::class)
public val scrapeResultUiModule: Module = module {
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
