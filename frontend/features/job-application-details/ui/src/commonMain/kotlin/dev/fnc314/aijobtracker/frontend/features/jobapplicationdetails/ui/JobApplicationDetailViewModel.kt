package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifact
import dev.fnc314.aijobtracker.frontend.core.data.factory.Factory
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.data.model.Confidence
import dev.fnc314.aijobtracker.frontend.core.data.model.DerivedFrom
import dev.fnc314.aijobtracker.frontend.core.data.model.EventActor
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEvent
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEventType
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.GetArtifactSignedUrlUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.GetEventsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.LoadArtifactsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.LoadCompaniesUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.LoadJobApplicationUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.RecordEventUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.UpdateApplicationStatusUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid

/**
 * Presentation ViewModel driving the application detail screen.
 *
 * Coordinates loading comprehensive record information, executing status and fit-score updates,
 * recording timeline events, and resolving backend access URLs for candidate artifacts.
 *
 * @param loadApplicationUseCase Use case fetching a specific application record.
 * @param loadCompaniesUseCase Use case loading company metadata and aliases.
 * @param getEventsUseCase Use case loading audit events from the application subcollection.
 * @param updateStatusUseCase Use case mutating the application lifecycle status.
 * @param recordEventUseCase Use case appending a new timeline event.
 * @param getSignedUrlUseCase Use case resolving download URLs for stored artifacts.
 * @param loadArtifactsUseCase Use case fetching artifacts associated with the application.
 */
public class JobApplicationDetailViewModel(
  private val loadApplicationUseCase: LoadJobApplicationUseCase,
  private val loadCompaniesUseCase: LoadCompaniesUseCase,
  private val getEventsUseCase: GetEventsUseCase,
  private val updateStatusUseCase: UpdateApplicationStatusUseCase,
  private val recordEventUseCase: RecordEventUseCase,
  private val getSignedUrlUseCase: GetArtifactSignedUrlUseCase,
  private val loadArtifactsUseCase: LoadArtifactsUseCase,
) : ViewModel() {

  private val _uiState = MutableStateFlow<JobApplicationDetailUiState>(JobApplicationDetailUiState.Loading)

  /**
   * Observable stream of [JobApplicationDetailUiState] reflecting the loaded detail record,
   * transient update indicators, or error states.
   */
  public val uiState: StateFlow<JobApplicationDetailUiState> = _uiState.asStateFlow()

  private val _artifactUrlsToOpen = Channel<String>(capacity = Channel.BUFFERED)

  /** One-time HTTP URLs resolved from cloud artifacts and ready to open in the platform browser. */
  public val artifactUrlsToOpen: Flow<String> = _artifactUrlsToOpen.receiveAsFlow()

  private var currentApplication: JobApplication? = null
  private var currentApplicationId: String? = null
  private var currentCompany: Company? = null
  private var currentEvents: List<TrackerEvent> = emptyList()
  private var currentArtifacts: List<TrackerArtifact> = emptyList()

  /**
   * Dispatches a user intent to be processed by this ViewModel.
   *
   * @param intent The [JobApplicationDetailUiIntent] to process.
   */
  public fun onIntent(intent: JobApplicationDetailUiIntent) {
    when (intent) {
      is JobApplicationDetailUiIntent.Load -> {
        handleLoad(intent.id)
      }

      JobApplicationDetailUiIntent.Refresh -> {
        handleRefresh()
      }

      is JobApplicationDetailUiIntent.UpdateStatus -> {
        handleUpdateStatus(
          intent.newStatus,
          intent.date,
          intent.note,
        )
      }

      is JobApplicationDetailUiIntent.RecordEvent -> {
        handleRecordEvent(
          intent.type,
          intent.notes,
          intent.scheduledAt,
        )
      }

      is JobApplicationDetailUiIntent.OpenArtifact -> {
        handleOpenArtifact(intent.artifactId)
      }

      is JobApplicationDetailUiIntent.ClickBack -> {
        handleClickBack()
      }
    }
  }

  private fun handleLoad(id: String) {
    currentApplicationId = id
    viewModelScope.launch {
      _uiState.value = JobApplicationDetailUiState.Loading
      try {
        val app = loadApplicationUseCase(LoadJobApplicationUseCase.Params(id = id))
        if (app == null) {
          _uiState.value = JobApplicationDetailUiState.Error("Application not found")
          return@launch
        }
        val companies = loadCompaniesUseCase(LoadCompaniesUseCase.Params(forceRefresh = false))
        val company = companies.find { it.name.equals(app.company, ignoreCase = true) }
        val events = getEventsUseCase(GetEventsUseCase.Params(applicationId = app.id))
        val artifacts = loadArtifactsUseCase(LoadArtifactsUseCase.Params(applicationId = app.id))
        currentApplication = app
        currentCompany = company
        currentEvents = events
        currentArtifacts = artifacts

        val model = createJobApplicationDetailUiModel(
          app = app,
          company = company,
          events = currentEvents,
          artifacts = currentArtifacts,
        )
        currentEvents = model.timelineEvents
        _uiState.value = JobApplicationDetailUiState.Content(
          model = model,
          isUpdating = false,
        )
      } catch (e: Exception) {
        _uiState.value = JobApplicationDetailUiState.Error(
          message = e.message ?: "Failed to load application",
        )
      }
    }
  }

  private fun handleRefresh() {
    val applicationId = currentApplicationId ?: return
    val content = _uiState.value as? JobApplicationDetailUiState.Content ?: return
    _uiState.value = content.copy(isRefreshing = true)

    viewModelScope.launch {
      try {
        val app = loadApplicationUseCase(LoadJobApplicationUseCase.Params(id = applicationId))
        if (app == null) {
          _uiState.value = JobApplicationDetailUiState.Error("Application not found")
          return@launch
        }

        val companies = loadCompaniesUseCase(LoadCompaniesUseCase.Params(forceRefresh = true))
        val company = companies.find { it.name.equals(app.company, ignoreCase = true) }
        val events = getEventsUseCase(GetEventsUseCase.Params(applicationId = app.id))
        val artifacts = loadArtifactsUseCase(LoadArtifactsUseCase.Params(applicationId = app.id))
        val model = createJobApplicationDetailUiModel(
          app = app,
          company = company,
          events = events,
          artifacts = artifacts,
        )

        currentApplication = app
        currentCompany = company
        currentEvents = model.timelineEvents
        currentArtifacts = artifacts
        val currentContent = _uiState.value as? JobApplicationDetailUiState.Content ?: return@launch
        _uiState.value = currentContent.copy(model = model, isRefreshing = true)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _uiState.value = JobApplicationDetailUiState.Error(
          message = e.message ?: "Failed to refresh application",
        )
      } finally {
        val currentContent = _uiState.value as? JobApplicationDetailUiState.Content
        if (currentContent?.isRefreshing == true) {
          _uiState.value = currentContent.copy(isRefreshing = false)
        }
      }
    }
  }

  private fun handleUpdateStatus(
    newStatus: TrackerStatus,
    date: String?,
    note: String?,
  ) {
    val app = currentApplication ?: return
    val currentContent = _uiState.value as? JobApplicationDetailUiState.Content ?: return
    _uiState.value = currentContent.copy(isUpdating = true)
    viewModelScope.launch {
      when (
        val result = updateStatusUseCase(
          UpdateApplicationStatusUseCase.Params(
            id = app.id,
            status = newStatus,
            date = date,
            note = note,
          ),
        )
      ) {
        is OperationResult.Success -> {
          currentApplication = result.value
          val updatedModel = createJobApplicationDetailUiModel(
            app = result.value,
            company = currentCompany,
            events = currentEvents,
            artifacts = currentArtifacts,
          )
          _uiState.value = JobApplicationDetailUiState.Content(
            model = updatedModel,
            isUpdating = false,
          )
        }

        is OperationResult.Failure -> {
          _uiState.value = JobApplicationDetailUiState.Error(
            message = result.message,
          )
        }
      }
    }
  }


  private fun handleRecordEvent(
    type: TrackerEventType,
    notes: String,
    scheduledAt: Instant?,
  ) {
    val app = currentApplication ?: return
    val currentContent = _uiState.value as? JobApplicationDetailUiState.Content ?: return
    _uiState.value = currentContent.copy(isUpdating = true)
    val event = Factory.createTrackerEvent(
      id = Uuid.random().toString(),
      applicationId = app.id,
      type = type,
      statusFrom = app.status,
      statusTo = null,
      note = notes.ifBlank { null },
      emailMessageId = null,
      actor = EventActor.USER,
      derivedFrom = DerivedFrom.MANUAL,
      confidence = Confidence.HIGH,
      createdAt = Clock.System.now(),
      scheduledAt = scheduledAt,
    )
    viewModelScope.launch {
      when (val result = recordEventUseCase(RecordEventUseCase.Params(event = event))) {
        is OperationResult.Success -> {
          currentEvents = currentEvents + event
          val updatedModel = createJobApplicationDetailUiModel(
            app = app,
            company = currentCompany,
            events = currentEvents,
            artifacts = currentArtifacts,
          )
          _uiState.value = JobApplicationDetailUiState.Content(
            model = updatedModel,
            isUpdating = false,
          )
        }

        is OperationResult.Failure -> {
          _uiState.value = JobApplicationDetailUiState.Error(
            message = result.message,
          )
        }
      }
    }
  }

  private fun handleOpenArtifact(artifactId: String) {
    val currentContent = _uiState.value as? JobApplicationDetailUiState.Content ?: return
    val artifact = currentContent.model.artifacts.find { it.id == artifactId } ?: return
    val storageUri = artifact.externalUrl?.takeIf { it.startsWith("gs://") }
      ?: artifact.storage?.let { "gs://${it.bucket}/${it.path}" }
      ?: return
    viewModelScope.launch {
      try {
        val url = getSignedUrlUseCase(GetArtifactSignedUrlUseCase.Params(path = storageUri))
        if (url.isNotBlank()) {
          _artifactUrlsToOpen.send(url)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // Handled gracefully
      }
    }
  }

  private fun handleClickBack() {
    _uiState.value = JobApplicationDetailUiState.NavigateBack
  }
}
