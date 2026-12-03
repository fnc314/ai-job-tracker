package dev.fnc314.aijobtracker.frontend.features.scraperesult.module

import dev.fnc314.aijobtracker.frontend.features.scraperesult.data.di.scrapeResultDataModule
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.di.scrapeResultDomainModule
import dev.fnc314.aijobtracker.frontend.features.scraperesult.ui.di.scrapeResultUiModule
import org.koin.core.module.Module
import org.koin.dsl.module

/** Top-level Koin module assembling data, domain, and UI layers for posting investigation. */
public val scrapeResultModule: Module = module {
  includes(scrapeResultDataModule, scrapeResultDomainModule, scrapeResultUiModule)
}
