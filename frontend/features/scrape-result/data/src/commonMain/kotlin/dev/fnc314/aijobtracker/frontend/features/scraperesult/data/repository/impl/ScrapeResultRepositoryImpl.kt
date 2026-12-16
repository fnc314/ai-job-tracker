package dev.fnc314.aijobtracker.frontend.features.scraperesult.data.repository.impl

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import dev.fnc314.aijobtracker.frontend.features.scraperesult.data.source.ScrapeResultDataSource
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.model.ScrapePostingDetail
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.repository.ScrapeResultRepository

/** Default [ScrapeResultRepository] implementation delegating to [ScrapeResultDataSource]. */
internal class ScrapeResultRepositoryImpl(private val dataSource: ScrapeResultDataSource) : ScrapeResultRepository {
  override suspend fun getPostingDetail(postingId: String): ScrapePostingDetail? =
    dataSource.getPostingDetail(postingId)

  override suspend fun rankPosting(postingId: String): ScrapePostingDetail? = dataSource.rankPosting(postingId)

  override suspend fun updatePostingStatus(postingId: String, status: ScrapedPostingStatus) =
    dataSource.updatePostingStatus(postingId, status)
}
