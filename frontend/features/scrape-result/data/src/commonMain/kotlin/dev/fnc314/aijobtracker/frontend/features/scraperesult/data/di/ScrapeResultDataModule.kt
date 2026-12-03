package dev.fnc314.aijobtracker.frontend.features.scraperesult.data.di

import dev.fnc314.aijobtracker.frontend.features.scraperesult.data.repository.impl.ScrapeResultRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.scraperesult.data.source.ScrapeResultDataSource
import dev.fnc314.aijobtracker.frontend.features.scraperesult.data.source.impl.StubScrapeResultDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.repository.ScrapeResultRepository
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

/** Dependency bindings for fixture-backed scrape investigation data. */
public val scrapeResultDataModule: Module = module {
  singleOf(::StubScrapeResultDataSourceImpl) bind ScrapeResultDataSource::class
  singleOf(::ScrapeResultRepositoryImpl) bind ScrapeResultRepository::class
}
