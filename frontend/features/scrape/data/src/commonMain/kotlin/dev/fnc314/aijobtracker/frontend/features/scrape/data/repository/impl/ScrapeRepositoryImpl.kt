package dev.fnc314.aijobtracker.frontend.features.scrape.data.repository.impl

import dev.fnc314.aijobtracker.frontend.features.scrape.data.source.ScrapeDataSource
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeLaunchConfig
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapePortalOption
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeSessionSummary
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingCard
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.repository.ScrapeRepository

/** Default [ScrapeRepository] delegating scrape session and posting operations to [ScrapeDataSource]. */
internal class ScrapeRepositoryImpl(private val dataSource: ScrapeDataSource) : ScrapeRepository {
  override suspend fun getPortalOptions(): List<ScrapePortalOption> = dataSource.getPortalOptions()
  override suspend fun getSessions(): List<ScrapeSessionSummary> = dataSource.getSessions()
  override suspend fun getPostings(sessionId: String): List<ScrapedPostingCard> = dataSource.getPostings(sessionId)
  override suspend fun launch(
    config: ScrapeLaunchConfig,
    onProgress: (completedPortals: Int, totalPortals: Int) -> Unit,
  ): String = dataSource.launch(config, onProgress)
  override suspend fun archive(sessionId: String) = dataSource.archive(sessionId)
  override suspend fun updatePostingStatus(postingId: String, status: ScrapedPostingStatus) =
    dataSource.updatePostingStatus(postingId, status)
  override suspend fun rankPosting(postingId: String): ScrapedPostingCard? = dataSource.rankPosting(postingId)
}
