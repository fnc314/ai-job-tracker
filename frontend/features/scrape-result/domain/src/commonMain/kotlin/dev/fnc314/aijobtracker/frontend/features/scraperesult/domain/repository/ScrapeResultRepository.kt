package dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.repository

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.model.ScrapePostingDetail

/** Repository contract for retrieving and triaging a scraped posting investigation. */
public interface ScrapeResultRepository {
  /** Loads posting detail when the investigation screen is opened. */
  public suspend fun getPostingDetail(postingId: String): ScrapePostingDetail?

  /** Applies a fixture-backed ranking request and returns updated detail. */
  public suspend fun rankPosting(postingId: String): ScrapePostingDetail?

  /** Updates the posting triage status. */
  public suspend fun updatePostingStatus(postingId: String, status: ScrapedPostingStatus)
}
