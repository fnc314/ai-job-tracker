package dev.fnc314.aijobtracker.frontend.features.scrape.data.di

import dev.fnc314.aijobtracker.frontend.features.scrape.data.repository.impl.ScrapeRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.scrape.data.source.ScrapeDataSource
import dev.fnc314.aijobtracker.frontend.features.scrape.data.source.impl.NetworkScrapeDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.repository.ScrapeRepository
import io.ktor.client.HttpClient
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

/** Dependency bindings for live scrape sessions and posting triage. */
public val scrapeDataModule: Module = module {
  single<ScrapeDataSource> { NetworkScrapeDataSourceImpl(get<HttpClient>()) }
  singleOf(::ScrapeRepositoryImpl) bind ScrapeRepository::class
}
