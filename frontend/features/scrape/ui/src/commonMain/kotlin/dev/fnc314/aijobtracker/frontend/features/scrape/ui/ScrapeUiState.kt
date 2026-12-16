package dev.fnc314.aijobtracker.frontend.features.scrape.ui

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapePortalOption
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeSessionSummary
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingCard

/** UI state for the main scrape feed screen. */
internal sealed interface ScrapeUiState {
  /** Initial loading state while fetching sessions, portals, and postings. */
  data object Loading : ScrapeUiState

  /** Full-screen error state displayed when initial loading fails. */
  data class Error(
    /** Human-readable error message describing the failure. */
    internal val message: String,
  ) : ScrapeUiState

  /** Loaded state containing scrape sessions, active postings, portal options, and transient progress flags. */
  data class Content(
    /** Recent scrape session summaries. */
    internal val sessions: List<ScrapeSessionSummary>,
    /** Currently selected scrape session ID, or `null` when no sessions exist. */
    internal val activeSessionId: String?,
    /** Scraped posting cards for [activeSessionId]. */
    internal val postings: List<ScrapedPostingCard>,
    /** Available portal search options for launching new scrapes. */
    internal val portalOptions: List<ScrapePortalOption> = emptyList(),
    /** Whether a pull-to-refresh sync is currently in progress. */
    internal val isRefreshing: Boolean = false,
    /** Inline recoverable error message shown above the feed, if any. */
    internal val errorMessage: String? = null,
    /** Whether a new scrape run is actively executing. */
    internal val isScraping: Boolean = false,
    /** Optional status message describing active scrape portal progress. */
    internal val scrapingProgressMessage: String? = null,
  ) : ScrapeUiState
}

/** User intents handled by [ScrapeViewModel]. */
internal sealed interface ScrapeUiIntent {
  /** Reloads sessions, portal options, and postings for the active session. */
  data object Refresh : ScrapeUiIntent

  /** Clears the current inline error banner message. */
  data object DismissError : ScrapeUiIntent

  /** Starts a new scrape run using the provided configuration. */
  data class Launch(
    /** Role and skill keywords to search for. */
    internal val keywords: List<String>,
    /** Identifiers of the job portals to scrape. */
    internal val portals: List<String>,
    /** Whether remote roles should be included in the search. */
    internal val includeRemote: Boolean,
  ) : ScrapeUiIntent

  /** Applies a triage [action] to the posting identified by [postingId]. */
  data class ApplyPostingAction(
    /** Unique identifier of the target scraped posting. */
    internal val postingId: String,
    /** Triage action to execute on the posting. */
    internal val action: PostingAction,
  ) : ScrapeUiIntent
}

/** Triage actions available on a scraped job posting card. */
internal enum class PostingAction {
  Apply,
  Investigate,
  Rank,
  Ignore,
}
