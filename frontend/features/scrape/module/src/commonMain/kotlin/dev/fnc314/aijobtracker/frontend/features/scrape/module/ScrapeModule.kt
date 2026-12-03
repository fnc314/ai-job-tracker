package dev.fnc314.aijobtracker.frontend.features.scrape.module

import dev.fnc314.aijobtracker.frontend.features.scrape.data.di.scrapeDataModule
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.di.scrapeDomainModule
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.di.scrapeUiModule
import org.koin.core.module.Module
import org.koin.dsl.module

/** Top-level Koin module assembling data, domain, and UI layers for scrape triage. */
public val scrapeModule: Module = module {
  includes(scrapeDataModule, scrapeDomainModule, scrapeUiModule)
}
