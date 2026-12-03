package dev.fnc314.aijobtracker.frontend.features.scrape.domain.repository

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeLaunchConfig
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeSessionSummary
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingCard
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus

/**
 * Repository contract for scrape sessions and posting triage.
 *
 * Phase 0.5 implementations provide deterministic fixture data; live transport is added later.
 */
public interface ScrapeRepository {
    /** Returns the available session summaries in date order. */
    public suspend fun getSessions(): List<ScrapeSessionSummary>

    /** Returns postings associated with a session. */
    public suspend fun getPostings(sessionId: String): List<ScrapedPostingCard>

    /** Creates a scrape session from the supplied launch options and returns its identifier. */
    public suspend fun launch(config: ScrapeLaunchConfig): String

    /** Removes a session from the active history. */
    public suspend fun archive(sessionId: String)

    /** Updates triage status for a posting. */
    public suspend fun updatePostingStatus(postingId: String, status: ScrapedPostingStatus)

    /** Returns the fixture-updated posting after applying a ranking request. */
    public suspend fun rankPosting(postingId: String): ScrapedPostingCard?
}
