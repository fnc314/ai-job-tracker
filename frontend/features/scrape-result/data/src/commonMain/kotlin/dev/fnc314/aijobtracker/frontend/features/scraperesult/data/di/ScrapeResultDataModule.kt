package dev.fnc314.aijobtracker.frontend.features.scraperesult.data.di

import dev.fnc314.aijobtracker.frontend.features.scraperesult.data.repository.impl.ScrapeResultRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.scraperesult.data.source.ScrapeResultDataSource
import dev.fnc314.aijobtracker.frontend.features.scraperesult.data.source.impl.NetworkScrapeResultDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.repository.ScrapeResultRepository
import io.ktor.client.HttpClient
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

/** Dependency bindings for live scrape investigation and ranking data. */
public val scrapeResultDataModule: Module = module {
  single<ScrapeResultDataSource> { NetworkScrapeResultDataSourceImpl(get<HttpClient>()) }
  singleOf(::ScrapeResultRepositoryImpl) bind ScrapeResultRepository::class
}
