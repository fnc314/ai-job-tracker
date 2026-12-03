package dev.fnc314.aijobtracker.frontend.features.scraperesult.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.model.ScrapePostingDetail
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.usecase.GetScrapePostingDetailUseCase
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.usecase.RankScrapePostingUseCase
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.usecase.UpdateScrapePostingStatusUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal sealed interface ScrapeResultUiState {
  data object Loading : ScrapeResultUiState
  data class Content(val detail: ScrapePostingDetail, val isRanking: Boolean = false) : ScrapeResultUiState
  data class Error(val message: String) : ScrapeResultUiState
}

internal class ScrapeResultViewModel(
  private val postingId: String,
  private val getDetail: GetScrapePostingDetailUseCase,
  private val rankPosting: RankScrapePostingUseCase,
  private val updateStatus: UpdateScrapePostingStatusUseCase,
) : ViewModel() {
  private val _uiState: MutableStateFlow<ScrapeResultUiState> =
    MutableStateFlow(ScrapeResultUiState.Loading)
  val uiState: StateFlow<ScrapeResultUiState> = _uiState.asStateFlow()

  init {
    refresh()
  }

  fun rank() {
    viewModelScope.launch {
      val current = _uiState.value as? ScrapeResultUiState.Content ?: return@launch
      _uiState.value = current.copy(isRanking = true)
      runCatching { rankPosting(postingId) }
        .onSuccess { detail ->
          _uiState.value = detail?.let(ScrapeResultUiState::Content)
            ?: ScrapeResultUiState.Error("Posting details are unavailable")
        }
        .onFailure { error ->
          _uiState.value = ScrapeResultUiState.Error(error.message ?: "Unable to rank posting")
        }
    }
  }

  fun markToApply() {
    viewModelScope.launch {
      updateStatus(postingId, ScrapedPostingStatus.ToApply)
    }
  }

  fun ignore() {
    viewModelScope.launch {
      updateStatus(postingId, ScrapedPostingStatus.Ignored)
    }
  }

  private fun refresh() {
    viewModelScope.launch {
      runCatching { getDetail(postingId) }
        .onSuccess { detail ->
          _uiState.value = detail?.let(ScrapeResultUiState::Content)
            ?: ScrapeResultUiState.Error("Posting details are unavailable")
        }
        .onFailure { error ->
          _uiState.value = ScrapeResultUiState.Error(error.message ?: "Unable to load posting details")
        }
    }
  }
}
