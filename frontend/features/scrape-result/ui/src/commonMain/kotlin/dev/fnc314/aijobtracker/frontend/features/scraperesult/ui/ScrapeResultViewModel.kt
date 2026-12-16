package dev.fnc314.aijobtracker.frontend.features.scraperesult.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.model.ScrapePostingDetail
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.usecase.GetScrapePostingDetailUseCase
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.usecase.RankScrapePostingUseCase
import dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.usecase.UpdateScrapePostingStatusUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** UI state for the scrape result detail screen. */
public sealed interface ScrapeResultUiState {
  /** Initial loading state while posting details are fetched. */
  public data object Loading : ScrapeResultUiState

  /** Loaded posting details state. */
  public data class Content(
    /** Detailed metadata and description for the scraped posting. */
    public val detail: ScrapePostingDetail,
    /** Whether an AI ranking request is currently in progress. */
    public val isRanking: Boolean = false,
  ) : ScrapeResultUiState

  /** Error state displaying a user-facing failure [message]. */
  public data class Error(
    /** Human-readable description of the error. */
    public val message: String,
  ) : ScrapeResultUiState
}

/** ViewModel managing loading, AI ranking, and status updates for a single scraped posting. */
public class ScrapeResultViewModel(
  private val postingId: String,
  private val getDetail: GetScrapePostingDetailUseCase,
  private val rankPosting: RankScrapePostingUseCase,
  private val updateStatus: UpdateScrapePostingStatusUseCase,
) : ViewModel() {
  private val uiStateFlow: MutableStateFlow<ScrapeResultUiState> =
    MutableStateFlow(ScrapeResultUiState.Loading)

  /** Current UI state observed by the scrape result screen. */
  public val uiState: StateFlow<ScrapeResultUiState> = uiStateFlow.asStateFlow()

  init {
    refresh()
  }

  /** Triggers AI ranking for the current posting and updates [uiState] with the result. */
  public fun rank() {
    viewModelScope.launch {
      val current = uiStateFlow.value as? ScrapeResultUiState.Content ?: return@launch
      uiStateFlow.value = current.copy(isRanking = true)
      try {
        val detail = rankPosting(postingId)
        uiStateFlow.value = detail?.let(ScrapeResultUiState::Content)
          ?: ScrapeResultUiState.Error("Posting details are unavailable")
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: Exception) {
        uiStateFlow.value = ScrapeResultUiState.Error(error.message ?: "Unable to rank posting")
      }
    }
  }

  /** Marks the current posting as queued to apply. */
  public fun markToApply() {
    viewModelScope.launch {
      try {
        updateStatus(postingId, ScrapedPostingStatus.ToApply)
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: Exception) {
        uiStateFlow.value = ScrapeResultUiState.Error(error.message ?: "Unable to update posting status")
      }
    }
  }

  /** Marks the current posting as ignored. */
  public fun ignore() {
    viewModelScope.launch {
      try {
        updateStatus(postingId, ScrapedPostingStatus.Ignored)
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: Exception) {
        uiStateFlow.value = ScrapeResultUiState.Error(error.message ?: "Unable to update posting status")
      }
    }
  }

  private fun refresh() {
    viewModelScope.launch {
      try {
        val detail = getDetail(postingId)
        uiStateFlow.value = detail?.let(ScrapeResultUiState::Content)
          ?: ScrapeResultUiState.Error("Posting details are unavailable")
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: Exception) {
        uiStateFlow.value = ScrapeResultUiState.Error(error.message ?: "Unable to load posting details")
      }
    }
  }
}
