package dev.fnc314.aijobtracker.frontend.features.scrape.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapeLaunchConfig
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.model.ScrapedPostingStatus
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.GetScrapePortalOptionsUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.GetScrapeSessionsUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.GetSessionPostingsUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.LaunchScrapeUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.RankPostingUseCase
import dev.fnc314.aijobtracker.frontend.features.scrape.domain.usecase.UpdatePostingStatusUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Shared session selection bus coordinating session navigation between history and feed screens. */
internal class ScrapeSessionSelector {
  private val selectedSessionIdFlow: MutableStateFlow<String?> = MutableStateFlow(null)

  /** Currently pending session ID selected by the user, or `null` when idle. */
  internal val selectedSessionId: StateFlow<String?> = selectedSessionIdFlow.asStateFlow()

  /** Publishes [sessionId] as the next scrape session to load. */
  internal fun select(sessionId: String) {
    selectedSessionIdFlow.value = sessionId
  }

  /** Clears any pending selected session ID after it has been consumed. */
  internal fun clear() {
    selectedSessionIdFlow.value = null
  }
}

/** ViewModel managing scrape sessions, portal options, posting triage actions, and async scrape launches. */
internal class ScrapeViewModel(
  private val getPortalOptions: GetScrapePortalOptionsUseCase,
  private val getSessions: GetScrapeSessionsUseCase,
  private val getPostings: GetSessionPostingsUseCase,
  private val launchScrape: LaunchScrapeUseCase,
  private val updatePostingStatus: UpdatePostingStatusUseCase,
  private val rankPosting: RankPostingUseCase,
  private val sessionSelector: ScrapeSessionSelector,
) : ViewModel() {
  private val uiStateFlow: MutableStateFlow<ScrapeUiState> = MutableStateFlow(ScrapeUiState.Loading)

  /** Current observable UI state for the scrape feed screen. */
  internal val uiState: StateFlow<ScrapeUiState> = uiStateFlow.asStateFlow()

  init {
    refresh()
    viewModelScope.launch {
      sessionSelector.selectedSessionId.collect { sessionId ->
        if (sessionId != null) {
          selectSession(sessionId)
          sessionSelector.clear()
        }
      }
    }
  }

  /** Loads postings for [sessionId] and switches the active session in [uiState]. */
  internal fun selectSession(sessionId: String) {
    viewModelScope.launch {
      try {
        val postings = getPostings(sessionId)
        val current = uiStateFlow.value
        if (current is ScrapeUiState.Content) {
          uiStateFlow.value = current.copy(
            activeSessionId = sessionId,
            postings = postings,
            errorMessage = null,
          )
        } else {
          val (sessions, portals) = coroutineScope {
            val sessionsResult = async { getSessions() }
            val portalsResult = async { getPortalOptions() }
            sessionsResult.await() to portalsResult.await()
          }
          uiStateFlow.value = ScrapeUiState.Content(sessions, sessionId, postings, portals)
        }
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: Exception) {
        showError(error.message ?: "Unable to load scrape session")
      }
    }
  }

  /** Dispatches a [ScrapeUiIntent] to refresh, launch scrapes, dismiss errors, or triage postings. */
  internal fun onIntent(intent: ScrapeUiIntent) {
    when (intent) {
      ScrapeUiIntent.Refresh -> {
        refresh()
      }

      ScrapeUiIntent.DismissError -> {
        val current = uiStateFlow.value
        if (current is ScrapeUiState.Content) {
          uiStateFlow.value = current.copy(errorMessage = null)
        }
      }

      is ScrapeUiIntent.Launch -> {
        viewModelScope.launch {
          updateScrapingState(isScraping = true)
          try {
            val sessionId = launchScrape(
              ScrapeLaunchConfig(
                roleKeywords = intent.keywords,
                selectedPortals = intent.portals,
                includeRemote = intent.includeRemote,
              ),
            ) { completedPortals, totalPortals ->
              updateScrapingState(
                isScraping = true,
                progressMessage = "Scraping job portals… $completedPortals of $totalPortals complete",
              )
            }
            updateScrapingState(isScraping = false)
            refresh(preferredSessionId = sessionId)
          } catch (cancelled: CancellationException) {
            throw cancelled
          } catch (error: Exception) {
            showError(error.message ?: "Unable to launch scrape")
          } finally {
            updateScrapingState(isScraping = false)
          }
        }
      }

      is ScrapeUiIntent.ApplyPostingAction -> {
        viewModelScope.launch {
          try {
            when (intent.action) {
              PostingAction.Apply -> updatePostingStatus(intent.postingId, ScrapedPostingStatus.ToApply)
              PostingAction.Investigate -> updatePostingStatus(intent.postingId, ScrapedPostingStatus.Investigating)
              PostingAction.Rank -> rankPosting(intent.postingId)
              PostingAction.Ignore -> updatePostingStatus(intent.postingId, ScrapedPostingStatus.Ignored)
            }
            refresh()
          } catch (cancelled: CancellationException) {
            throw cancelled
          } catch (error: Exception) {
            showError(error.message ?: "Unable to update scraped posting")
          }
        }
      }
    }
  }

  private fun refresh(preferredSessionId: String? = null) {
    val stateBeforeRefresh = uiStateFlow.value
    val previouslyActiveSessionId = (stateBeforeRefresh as? ScrapeUiState.Content)?.activeSessionId
    viewModelScope.launch {
      if (stateBeforeRefresh is ScrapeUiState.Content) {
        uiStateFlow.value = stateBeforeRefresh.copy(isRefreshing = true)
      } else {
        uiStateFlow.value = ScrapeUiState.Loading
      }
      try {
        val (sessions, portals) = coroutineScope {
          val sessionsResult = async { getSessions() }
          val portalsResult = async { getPortalOptions() }
          sessionsResult.await() to portalsResult.await()
        }
        val activeSessionId = sessions.firstOrNull { it.sessionId == preferredSessionId }?.sessionId
          ?: sessions.firstOrNull { it.sessionId == previouslyActiveSessionId }?.sessionId
          ?: sessions.firstOrNull()?.sessionId
        val postings = activeSessionId?.let { getPostings(it) }.orEmpty()
        uiStateFlow.value = ScrapeUiState.Content(sessions, activeSessionId, postings, portals)
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: Exception) {
        showError(error.message ?: "Unable to load scrape sessions")
      }
    }
  }

  private fun showError(message: String) {
    val current = uiStateFlow.value
    uiStateFlow.value = if (current is ScrapeUiState.Content) {
      current.copy(
        isRefreshing = false,
        isScraping = false,
        scrapingProgressMessage = null,
        errorMessage = message,
      )
    } else {
      ScrapeUiState.Error(message)
    }
  }

  private fun updateScrapingState(isScraping: Boolean, progressMessage: String? = null) {
    val current = uiStateFlow.value as? ScrapeUiState.Content ?: return
    uiStateFlow.value = current.copy(
      isScraping = isScraping,
      scrapingProgressMessage = progressMessage,
    )
  }
}
