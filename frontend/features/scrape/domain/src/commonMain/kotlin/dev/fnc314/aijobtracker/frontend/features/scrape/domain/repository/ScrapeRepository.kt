package dev.fnc314.aijobtracker.frontend.features.scrape.domain.repository

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeLaunchConfig
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapePortalOption
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeSessionSummary
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingCard
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus

/**
 * Repository contract for scrape sessions and posting triage.
 *
 * Implementations provide live sessions, portal choices, and posting triage operations.
 */
public interface ScrapeRepository {
  /** Returns the registered portal choices available for a scrape run. */
  public suspend fun getPortalOptions(): List<ScrapePortalOption>

  /** Returns the available session summaries in date order. */
  public suspend fun getSessions(): List<ScrapeSessionSummary>

  /** Returns postings associated with a session. */
  public suspend fun getPostings(sessionId: String): List<ScrapedPostingCard>

  /**
   * Creates a scrape session and reports portal completion as the asynchronous run progresses.
   *
   * @param config Selected role keywords, portals, and remote-posting preference.
   * @param onProgress Called with the number of completed portals and the total portal count.
   * @return Identifier of the completed scrape session.
   */
  public suspend fun launch(
    config: ScrapeLaunchConfig,
    onProgress: (completedPortals: Int, totalPortals: Int) -> Unit = { _, _ -> },
  ): String

  /** Removes a session from the active history. */
  public suspend fun archive(sessionId: String)

  /** Updates triage status for a posting. */
  public suspend fun updatePostingStatus(postingId: String, status: ScrapedPostingStatus)

  /** Returns the fixture-updated posting after applying a ranking request. */
  public suspend fun rankPosting(postingId: String): ScrapedPostingCard?
}
