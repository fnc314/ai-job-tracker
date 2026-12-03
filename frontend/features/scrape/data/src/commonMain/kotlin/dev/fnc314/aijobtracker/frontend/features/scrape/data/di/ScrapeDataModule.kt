package dev.fnc314.aijobtracker.frontend.features.scrape.data.di

import dev.fnc314.aijobtracker.frontend.features.scrape.data.repository.impl.ScrapeRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.scrape.data.source.ScrapeDataSource
import dev.fnc314.aijobtracker.frontend.features.scrape.data.source.impl.StubScrapeDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.repository.ScrapeRepository
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

/** Dependency bindings for the deterministic Phase 0.5 scrape data source. */
public val scrapeDataModule: Module = module {
  singleOf(::StubScrapeDataSourceImpl) bind ScrapeDataSource::class
  singleOf(::ScrapeRepositoryImpl) bind ScrapeRepository::class
}
