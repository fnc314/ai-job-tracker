package dev.fnc314.aijobtracker.frontend.features.scrape.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeSessionSummary
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.ArchiveScrapeSessionUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.GetScrapeSessionsUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** UI state for the scrape session history screen. */
internal sealed interface ScrapeHistoryUiState {
  /** Initial loading state while fetching saved scrape sessions. */
  data object Loading : ScrapeHistoryUiState

  /** Loaded state holding the available [sessions] and pull-to-refresh indicator. */
  data class Content(
    /** Saved scrape session summaries to display. */
    internal val sessions: List<ScrapeSessionSummary>,
    /** Whether a pull-to-refresh fetch is currently in flight. */
    internal val isRefreshing: Boolean = false,
  ) : ScrapeHistoryUiState

  /** Terminal error state displaying [message]. */
  data class Error(
    /** Human-readable error message describing the failure. */
    internal val message: String,
  ) : ScrapeHistoryUiState
}

/** User intents handled by [ScrapeHistoryViewModel]. */
internal sealed interface ScrapeHistoryUiIntent {
  /** Reloads the list of saved scrape sessions. */
  data object Refresh : ScrapeHistoryUiIntent

  /** Archives and removes the scrape session identified by [sessionId]. */
  data class Archive(
    /** Unique identifier of the scrape session to archive. */
    internal val sessionId: String,
  ) : ScrapeHistoryUiIntent
}

/** ViewModel managing scrape history loading, refresh, and session archival. */
internal class ScrapeHistoryViewModel(
  private val getSessions: GetScrapeSessionsUseCase,
  private val archiveSession: ArchiveScrapeSessionUseCase,
) : ViewModel() {
  private val uiStateFlow: MutableStateFlow<ScrapeHistoryUiState> =
    MutableStateFlow(ScrapeHistoryUiState.Loading)

  /** Current observable UI state for the scrape history screen. */
  internal val uiState: StateFlow<ScrapeHistoryUiState> = uiStateFlow.asStateFlow()

  init {
    refresh()
  }

  /** Dispatches a [ScrapeHistoryUiIntent] to refresh or archive scrape sessions. */
  internal fun onIntent(intent: ScrapeHistoryUiIntent) {
    when (intent) {
      ScrapeHistoryUiIntent.Refresh -> refresh()
      is ScrapeHistoryUiIntent.Archive -> archive(intent.sessionId)
    }
  }

  private fun archive(sessionId: String) {
    viewModelScope.launch {
      try {
        archiveSession(sessionId)
        refresh()
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: Exception) {
        uiStateFlow.value = ScrapeHistoryUiState.Error(error.message ?: "Unable to archive scrape session")
      }
    }
  }

  private fun refresh() {
    val stateBeforeRefresh = uiStateFlow.value
    viewModelScope.launch {
      if (stateBeforeRefresh is ScrapeHistoryUiState.Content) {
        uiStateFlow.value = stateBeforeRefresh.copy(isRefreshing = true)
      } else {
        uiStateFlow.value = ScrapeHistoryUiState.Loading
      }
      try {
        uiStateFlow.value = ScrapeHistoryUiState.Content(getSessions())
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: Exception) {
        uiStateFlow.value = ScrapeHistoryUiState.Error(error.message ?: "Unable to load scrape history")
      }
    }
  }
}
