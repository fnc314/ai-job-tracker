package dev.fnc314.aijobtracker.frontend.features.scrape.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeLaunchConfig
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.GetScrapeSessionsUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.GetSessionPostingsUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.LaunchScrapeUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.RankPostingUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.UpdatePostingStatusUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class ScrapeViewModel(
  private val getSessions: GetScrapeSessionsUseCase,
  private val getPostings: GetSessionPostingsUseCase,
  private val launchScrape: LaunchScrapeUseCase,
  private val updatePostingStatus: UpdatePostingStatusUseCase,
  private val rankPosting: RankPostingUseCase,
) : ViewModel() {
  private val _uiState: MutableStateFlow<ScrapeUiState> = MutableStateFlow(ScrapeUiState.Loading)
  val uiState: StateFlow<ScrapeUiState> = _uiState.asStateFlow()

  init {
    refresh()
  }

  fun onIntent(intent: ScrapeUiIntent) {
    when (intent) {
      ScrapeUiIntent.Refresh -> refresh()
      is ScrapeUiIntent.Launch -> viewModelScope.launch {
        launchScrape(
          ScrapeLaunchConfig(
            roleKeywords = intent.keywords,
            selectedPortals = intent.portals,
            includeRemote = intent.includeRemote,
          ),
        )
        refresh()
      }
      is ScrapeUiIntent.ApplyPostingAction -> viewModelScope.launch {
        when (intent.action) {
          PostingAction.Apply -> updatePostingStatus(intent.postingId, ScrapedPostingStatus.ToApply)
          PostingAction.Investigate -> updatePostingStatus(intent.postingId, ScrapedPostingStatus.Investigating)
          PostingAction.Rank -> rankPosting(intent.postingId)
          PostingAction.Ignore -> updatePostingStatus(intent.postingId, ScrapedPostingStatus.Ignored)
        }
        refresh()
      }
    }
  }

  private fun refresh() {
    viewModelScope.launch {
      _uiState.value = ScrapeUiState.Loading
      runCatching { getSessions() }
        .onSuccess { sessions ->
          val activeSessionId = sessions.firstOrNull()?.sessionId
          val postings = activeSessionId?.let { getPostings(it) }.orEmpty()
          _uiState.value = ScrapeUiState.Content(sessions, activeSessionId, postings)
        }
        .onFailure { error ->
          _uiState.value = ScrapeUiState.Error(error.message ?: "Unable to load scrape sessions")
        }
    }
  }
}
