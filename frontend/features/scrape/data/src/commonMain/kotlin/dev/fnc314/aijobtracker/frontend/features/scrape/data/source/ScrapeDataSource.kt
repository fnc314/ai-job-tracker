package dev.fnc314.aijobtracker.frontend.features.scrape.data.source

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeLaunchConfig
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapePortalOption
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeSessionSummary
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingCard
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus

/** Data source for managing scrape sessions, portal options, and scraped job postings. */
internal interface ScrapeDataSource {
  /** Returns all available job portal search options. */
  suspend fun getPortalOptions(): List<ScrapePortalOption>

  /** Returns recent scrape session summaries. */
  suspend fun getSessions(): List<ScrapeSessionSummary>

  /** Returns all scraped posting cards belonging to [sessionId]. */
  suspend fun getPostings(sessionId: String): List<ScrapedPostingCard>

  /** Launches a scrape run using [config], reporting portal progress via [onProgress], and returns the session ID. */
  suspend fun launch(
    config: ScrapeLaunchConfig,
    onProgress: (completedPortals: Int, totalPortals: Int) -> Unit = { _, _ -> },
  ): String

  /** Archives and removes the scrape session identified by [sessionId]. */
  suspend fun archive(sessionId: String)

  /** Updates the triage [status] for the scraped posting identified by [postingId]. */
  suspend fun updatePostingStatus(postingId: String, status: ScrapedPostingStatus)

  /** Triggers AI fit ranking for [postingId] and returns the updated card, or `null` if unavailable. */
  suspend fun rankPosting(postingId: String): ScrapedPostingCard?
}
