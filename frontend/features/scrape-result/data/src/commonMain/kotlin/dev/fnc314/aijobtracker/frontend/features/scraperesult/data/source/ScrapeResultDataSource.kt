package dev.fnc314.aijobtracker.frontend.features.scraperesult.data.source

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.model.ScrapePostingDetail

internal interface ScrapeResultDataSource {
  suspend fun getPostingDetail(postingId: String): ScrapePostingDetail?
  suspend fun rankPosting(postingId: String): ScrapePostingDetail?
  suspend fun updatePostingStatus(postingId: String, status: ScrapedPostingStatus)
}
