package dev.fnc314.aijobtracker.frontend.features.scrape.data.di

import dev.fnc314.aijobtracker.frontend.features.scrape.data.repository.impl.ScrapeRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.scrape.data.source.ScrapeDataSource
import dev.fnc314.aijobtracker.frontend.features.scrape.data.source.impl.NetworkScrapeDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.repository.ScrapeRepository
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/** Dependency bindings for live scrape sessions and posting triage. */
public val scrapeDataModule: Module = module {
  single<NetworkScrapeDataSourceImpl>() bind ScrapeDataSource::class
  single<ScrapeRepositoryImpl>() bind ScrapeRepository::class
}
