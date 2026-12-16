package dev.fnc314.aijobtracker.frontend.features.scraperesult.data.source

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.model.ScrapePostingDetail

/** Data source contract for fetching, ranking, and updating scraped posting details. */
internal interface ScrapeResultDataSource {
  /** Loads full details for the posting identified by [postingId], or `null` if unavailable. */
  suspend fun getPostingDetail(postingId: String): ScrapePostingDetail?

  /** Requests AI ranking for the posting identified by [postingId] and returns updated details. */
  suspend fun rankPosting(postingId: String): ScrapePostingDetail?

  /** Updates the review [status] for the posting identified by [postingId]. */
  suspend fun updatePostingStatus(postingId: String, status: ScrapedPostingStatus)
}
