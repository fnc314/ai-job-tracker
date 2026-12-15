package dev.fnc314.aijobtracker.frontend.features.scrape.ui

import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapePortalOption
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeSessionSummary
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingCard

internal sealed interface ScrapeUiState {
  data object Loading : ScrapeUiState
  data class Error(val message: String) : ScrapeUiState
  data class Content(
    val sessions: List<ScrapeSessionSummary>,
    val activeSessionId: String?,
    val postings: List<ScrapedPostingCard>,
    val portalOptions: List<ScrapePortalOption> = emptyList(),
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val isScraping: Boolean = false,
    val scrapingProgressMessage: String? = null,
  ) : ScrapeUiState
}

internal sealed interface ScrapeUiIntent {
  data object Refresh : ScrapeUiIntent
  data object DismissError : ScrapeUiIntent
  data class Launch(
    val keywords: List<String>,
    val portals: List<String>,
    val includeRemote: Boolean,
  ) : ScrapeUiIntent
  data class ApplyPostingAction(val postingId: String, val action: PostingAction) : ScrapeUiIntent
}

internal enum class PostingAction {
  Apply,
  Investigate,
  Rank,
  Ignore,
}
