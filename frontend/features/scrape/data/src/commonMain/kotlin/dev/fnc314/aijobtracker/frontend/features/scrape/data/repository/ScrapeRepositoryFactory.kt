package dev.fnc314.aijobtracker.frontend.features.scrape.data.repository

import dev.fnc314.aijobtracker.frontend.features.scrape.data.repository.impl.ScrapeRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.scrape.data.source.impl.NetworkScrapeDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.repository.ScrapeRepository
import io.ktor.client.HttpClient

/** Creates a [ScrapeRepository] backed by [NetworkScrapeDataSourceImpl] using [client]. */
public fun createScrapeRepository(client: HttpClient): ScrapeRepository =
  ScrapeRepositoryImpl(NetworkScrapeDataSourceImpl(client))
