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
  data class Content(val sessions: List<ScrapeSessionSummary>) : ScrapeHistoryUiState
  data class Error(val message: String) : ScrapeHistoryUiState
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

  fun archive(sessionId: String) {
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
    viewModelScope.launch {
      _uiState.value = ScrapeHistoryUiState.Loading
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
