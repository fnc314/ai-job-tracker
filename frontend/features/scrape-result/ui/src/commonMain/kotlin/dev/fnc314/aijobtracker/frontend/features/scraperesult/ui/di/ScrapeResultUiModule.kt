package dev.fnc314.aijobtracker.frontend.features.scraperesult.ui.di

import dev.fnc314.aijobtracker.frontend.features.scraperesult.ui.ScrapeResultEntryRegistry
import dev.fnc314.aijobtracker.frontend.features.scraperesult.ui.ScrapeResultViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Koin bindings for the posting investigation screen and navigation registry. */
public val scrapeResultUiModule: Module = module {
  viewModel { parameters ->
    ScrapeResultViewModel(
      postingId = parameters.get(),
      getDetail = get(),
      rankPosting = get(),
      updateStatus = get(),
    )
  }
  singleOf(::ScrapeResultEntryRegistry)
}
