package dev.fnc314.aijobtracker.frontend.features.scrape.ui.di

import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeEntryRegistry
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeHistoryViewModel
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeSessionSelector
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Koin bindings for scrape screens, view models, and navigation entries. */
public val scrapeUiModule: Module = module {
  singleOf(::ScrapeSessionSelector)
  viewModelOf(::ScrapeViewModel)
  viewModelOf(::ScrapeHistoryViewModel)
  singleOf(::ScrapeEntryRegistry)
}
