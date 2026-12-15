package dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeLaunchConfig
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapePortalOption
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeSessionSummary
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingCard
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus

/** Loads portal choices accepted by the scrape service. */
public fun interface GetScrapePortalOptionsUseCase {
  /** @return Search portals available for a new scrape run. */
  public suspend operator fun invoke(): List<ScrapePortalOption>
}

/** Loads session summaries for the scrape feed and history. */
public fun interface GetScrapeSessionsUseCase {
  /** @return Available scrape sessions in date order. */
  public suspend operator fun invoke(): List<ScrapeSessionSummary>
}

/** Loads postings associated with one scrape session. */
public fun interface GetSessionPostingsUseCase {
  /** @param sessionId Identifier of the owning session. */
  public suspend operator fun invoke(sessionId: String): List<ScrapedPostingCard>
}

/** Creates a scrape session from user-selected options. */
public fun interface LaunchScrapeUseCase {
  /**
   * Launches a scrape run and forwards portal completion progress as it becomes available.
   *
   * @param config Selected role keywords, portals, and remote-posting preference.
   * @param onProgress Called with the number of completed portals and the total portal count.
   * @return Identifier of the completed scrape session.
   */
  public suspend operator fun invoke(
    config: ScrapeLaunchConfig,
    onProgress: (completedPortals: Int, totalPortals: Int) -> Unit,
  ): String
}

/** Archives a scrape session out of the active history. */
public fun interface ArchiveScrapeSessionUseCase {
  /** @param sessionId Identifier of the session to archive. */
  public suspend operator fun invoke(sessionId: String)
}

/** Changes the triage state of a scraped posting. */
public fun interface UpdatePostingStatusUseCase {
  /** @param postingId Posting identifier. @param status New triage state. */
  public suspend operator fun invoke(postingId: String, status: ScrapedPostingStatus)
}

/** Requests a deterministic fixture ranking for one posting. */
public fun interface RankPostingUseCase {
  /** @param postingId Posting identifier. @return Updated posting, or null if unavailable. */
  public suspend operator fun invoke(postingId: String): ScrapedPostingCard?
}
