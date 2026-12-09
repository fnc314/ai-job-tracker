package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.FilterJobApplicationsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.FilterJobApplicationsUseCase.ApplicationAge
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.LoadAllJobApplicationsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.ObserveJobApplicationsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.SortJobApplicationsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.SortJobApplicationsUseCase.SortColumn
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.time.Instant

/**
 * Architecture ViewModel coordinating state and intents for the Job Applications List dashboard.
 *
 * Implements MVI unidirectional data flow: processes [JobApplicationsListUiIntent] actions,
 * executes domain use cases ([LoadAllJobApplicationsUseCase], [FilterJobApplicationsUseCase], [SortJobApplicationsUseCase]),
 * and exposes reactive UI state via [uiState].
 */
public class JobApplicationsListViewModel(
  private val loadAll: LoadAllJobApplicationsUseCase,
  private val observeApplications: ObserveJobApplicationsUseCase,
  private val filterApplications: FilterJobApplicationsUseCase,
  private val sortApplications: SortJobApplicationsUseCase,
) : ViewModel() {

  private val _uiState: MutableStateFlow<JobApplicationsListUiState> =
    MutableStateFlow(JobApplicationsListUiState.Loading)

  /**
   * Observable stream emitting current [JobApplicationsListUiState] updates.
   */
  public val uiState: StateFlow<JobApplicationsListUiState> = _uiState.asStateFlow()

  private var rawApplications: List<JobApplication> = emptyList()
  private var currentStatusFilter: TrackerStatus = TrackerStatus.NONE
  private var currentAgeFilter: ApplicationAge = ApplicationAge.NONE
  private var currentSortColumn: SortColumn = SortColumn.DATE_CREATED
  private var currentSortAscending: Boolean = false
  private var lastContentState: JobApplicationsListUiState.Content? = null
  private var hasLoadedApplications: Boolean = false

  init {
    viewModelScope.launch {
      observeApplications().collect { applications ->
        if (applications.isNotEmpty() || hasLoadedApplications) {
          rawApplications = applications
          applyFilterAndSort(isRefreshing = false)
        }
      }
    }
    loadApplications(isRefresh = false)
  }

  /**
   * Processes user interaction intents dispatched from the UI.
   *
   * @param intent The [JobApplicationsListUiIntent] to handle.
   */
  public fun onIntent(intent: JobApplicationsListUiIntent) {
    when (intent) {
      is JobApplicationsListUiIntent.SelectApplication -> {
        _uiState.value = JobApplicationsListUiState.NavigateToDetail(applicationId = intent.id)
      }

      is JobApplicationsListUiIntent.ChangeFilter -> {
        currentStatusFilter = intent.status
        currentAgeFilter = intent.age
        applyFilterAndSort(isRefreshing = false)
      }

      is JobApplicationsListUiIntent.ChangeSort -> {
        currentSortColumn = intent.column
        currentSortAscending = intent.ascending
        applyFilterAndSort(isRefreshing = false)
      }

      JobApplicationsListUiIntent.Refresh -> {
        currentSortColumn = SortColumn.DATE_CREATED
        currentSortAscending = false
        loadApplications(isRefresh = true)
      }

      JobApplicationsListUiIntent.ClickAddApplication -> {
        _uiState.value = JobApplicationsListUiState.NavigateToAddApplication
      }

      JobApplicationsListUiIntent.ClickAddLead -> {
        _uiState.value = JobApplicationsListUiState.NavigateToAddLead
      }

      JobApplicationsListUiIntent.ClickEdits -> {
        _uiState.value = JobApplicationsListUiState.NavigateToEdits
      }

      JobApplicationsListUiIntent.ClickSettings -> {
        _uiState.value = JobApplicationsListUiState.NavigateToSettings
      }

      JobApplicationsListUiIntent.ResetNavigation -> {
        lastContentState?.let { _uiState.value = it }
        revalidateCacheIfStale()
      }
    }
  }

  private fun revalidateCacheIfStale() {
    viewModelScope.launch {
      when (val result = loadAll(LoadAllJobApplicationsUseCase.Params(forceRefresh = false))) {
        is OperationResult.Success -> {
          hasLoadedApplications = true
          rawApplications = result.value
          applyFilterAndSort(isRefreshing = false)
        }

        is OperationResult.Failure -> {
          if (lastContentState == null) {
            _uiState.value = JobApplicationsListUiState.Error(message = result.message)
          }
        }
      }
    }
  }

  private fun loadApplications(isRefresh: Boolean) {
    viewModelScope.launch {
      if (!isRefresh) {
        _uiState.value = JobApplicationsListUiState.Loading
      } else {
        val current = _uiState.value
        if (current is JobApplicationsListUiState.Content) {
          _uiState.value = current.copy(isRefreshing = true)
        }
      }
      when (val result = loadAll(LoadAllJobApplicationsUseCase.Params(forceRefresh = isRefresh))) {
        is OperationResult.Success -> {
          hasLoadedApplications = true
          rawApplications = result.value
          applyFilterAndSort(isRefreshing = false)
        }

        is OperationResult.Failure -> {
          _uiState.value = JobApplicationsListUiState.Error(message = result.message)
        }
      }
    }
  }

  private fun applyFilterAndSort(isRefreshing: Boolean) {
    viewModelScope.launch {
      try {
        val filtered = filterApplications(
          FilterJobApplicationsUseCase.Params(
            applications = rawApplications,
            status = currentStatusFilter,
            age = currentAgeFilter,
          ),
        )
        val sorted = sortApplications(
          SortJobApplicationsUseCase.Params(
            applications = filtered,
            column = currentSortColumn,
            ascending = currentSortAscending,
          ),
        )
        val uiModels = sorted.map { it.toUiModel() }.toImmutableList()
        val content = JobApplicationsListUiState.Content(
          applications = uiModels,
          statusFilter = currentStatusFilter,
          ageFilter = currentAgeFilter,
          sortColumn = currentSortColumn,
          sortAscending = currentSortAscending,
          isRefreshing = isRefreshing,
        )
        lastContentState = content
        _uiState.value = content
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _uiState.value = JobApplicationsListUiState.Error(
          message = e.message
            ?: "Failed to filter applications",
        )
      }
    }
  }

  private fun JobApplication.toUiModel(): JobApplicationItemUiModel = JobApplicationItemUiModel(
    id = id,
    companyName = company,
    roleTitle = role
      ?: "",
    locationText = location,
    status = status,
    statusDisplayName = status.displayName(),
    fitScore = fitScore,
    fitScoreText = fitScore?.let { "Fit $it" },
    createdAt = createdAt,
    updatedAt = updatedAt,
    firstActivityAt = timeline?.firstActivityAt
      ?: Instant.DISTANT_PAST,
    isAutoSynced = emailMessageIds.isNotEmpty(),
    emailCount = emailMessageIds.size,
    onClickIntent = JobApplicationsListUiIntent.SelectApplication(id),
  )
}
