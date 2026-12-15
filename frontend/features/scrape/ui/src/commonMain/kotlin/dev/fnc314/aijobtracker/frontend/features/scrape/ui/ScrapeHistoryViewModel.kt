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

internal sealed interface ScrapeHistoryUiState {
  data object Loading : ScrapeHistoryUiState
  data class Content(val sessions: List<ScrapeSessionSummary>, val isRefreshing: Boolean = false) :
    ScrapeHistoryUiState
  data class Error(val message: String) : ScrapeHistoryUiState
}

internal sealed interface ScrapeHistoryUiIntent {
  data object Refresh : ScrapeHistoryUiIntent
  data class Archive(val sessionId: String) : ScrapeHistoryUiIntent
}

internal class ScrapeHistoryViewModel(
  private val getSessions: GetScrapeSessionsUseCase,
  private val archiveSession: ArchiveScrapeSessionUseCase,
) : ViewModel() {
  private val _uiState: MutableStateFlow<ScrapeHistoryUiState> =
    MutableStateFlow(ScrapeHistoryUiState.Loading)
  val uiState: StateFlow<ScrapeHistoryUiState> = _uiState.asStateFlow()

  init {
    refresh()
  }

  fun onIntent(intent: ScrapeHistoryUiIntent) {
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
        _uiState.value = ScrapeHistoryUiState.Error(error.message ?: "Unable to archive scrape session")
      }
    }
  }

  private fun refresh() {
    val stateBeforeRefresh = _uiState.value
    viewModelScope.launch {
      if (stateBeforeRefresh is ScrapeHistoryUiState.Content) {
        _uiState.value = stateBeforeRefresh.copy(isRefreshing = true)
      } else {
        _uiState.value = ScrapeHistoryUiState.Loading
      }
      try {
        _uiState.value = ScrapeHistoryUiState.Content(getSessions())
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: Exception) {
        _uiState.value = ScrapeHistoryUiState.Error(error.message ?: "Unable to load scrape history")
      }
    }
  }
}
