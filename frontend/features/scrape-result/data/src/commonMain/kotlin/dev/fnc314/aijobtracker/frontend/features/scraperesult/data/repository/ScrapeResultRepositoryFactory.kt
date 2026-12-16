package dev.fnc314.aijobtracker.frontend.features.scraperesult.data.repository

import dev.fnc314.aijobtracker.frontend.features.scraperesult.data.repository.impl.ScrapeResultRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.scraperesult.data.source.impl.NetworkScrapeResultDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.repository.ScrapeResultRepository
import io.ktor.client.HttpClient

/** Creates a [ScrapeResultRepository] backed by [NetworkScrapeResultDataSourceImpl] using [client]. */
public fun createScrapeResultRepository(client: HttpClient): ScrapeResultRepository =
  ScrapeResultRepositoryImpl(NetworkScrapeResultDataSourceImpl(client))
