package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui

import dev.fnc314.aijobtracker.frontend.core.artifacts.model.ArtifactStorage
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifact
import dev.fnc314.aijobtracker.frontend.core.data.factory.Factory
import dev.fnc314.aijobtracker.frontend.core.data.model.ApplicationChannel
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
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
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
internal class JobApplicationDetailViewModelTest {

  private val testDispatcher = StandardTestDispatcher()

  private val sampleApplication = JobApplication(
    id = "app_1",
    company = "Acme Corp",
    role = "Staff Android Engineer",
    location = "Remote",
    status = TrackerStatus.SUBMITTED,
    channel = ApplicationChannel.LINKEDIN,
    jobId = "job_1",
    jobUrl = "https://example.com/job/1",
    description = "Role description",
    tags = persistentListOf("Android", "Kotlin"),
    contactIds = persistentListOf(),
    compensation = null,
    locationDetail = null,
    fitRating = 85,
    fitEvaluation = null,
    counters = null,
    timeline = null,
    notesRendered = "First note\nSecond note",
    createdAt = Instant.fromEpochMilliseconds(1000L),
    updatedAt = Instant.fromEpochMilliseconds(2000L),
    jobApplicationUrl = "https://example.com/app/1",
  )

  private val sampleCompany = Company(
    id = "comp_1",
    name = "Acme Corp",
    aliases = listOf("Acme"),
    website = "https://acme.com",
    industry = "Technology",
    createdAt = Instant.DISTANT_PAST,
    updatedAt = Instant.DISTANT_PAST,
  )

  private class FakeLoadJobApplicationUseCase(
    var application: JobApplication? = null,
    var shouldThrow: Boolean = false,
  ) : LoadJobApplicationUseCase {
    var lastParams: LoadJobApplicationUseCase.Params? = null
    override suspend fun invoke(params: LoadJobApplicationUseCase.Params): JobApplication? {
      lastParams = params
      if (shouldThrow) {
        throw IllegalStateException("Network failure")
      }
      return if (params.id == application?.id) {
        application
      } else {
        null
      }
    }
  }

  private class FakeLoadCompaniesUseCase(var companies: List<Company> = emptyList()) : LoadCompaniesUseCase {
    var lastParams: LoadCompaniesUseCase.Params? = null
    override suspend fun invoke(params: LoadCompaniesUseCase.Params): List<Company> {
      lastParams = params
      return companies
    }
  }

  private class FakeUpdateApplicationStatusUseCase(
    var updatedApplication: JobApplication? = null,
    var failureMessage: String? = null,
  ) : UpdateApplicationStatusUseCase {
    var lastParams: UpdateApplicationStatusUseCase.Params? = null
    override suspend fun invoke(params: UpdateApplicationStatusUseCase.Params): OperationResult<JobApplication> {
      lastParams = params
      failureMessage?.let { return OperationResult.Failure(it) }
      val updated = updatedApplication ?: return OperationResult.Failure("Not configured")
      return OperationResult.Success(updated)
    }
  }

  private class FakeRecordEventUseCase(var failureMessage: String? = null) : RecordEventUseCase {
    var lastRecordedEventId: String? = null
    override suspend fun invoke(params: RecordEventUseCase.Params): OperationResult<String> {
      failureMessage?.let { return OperationResult.Failure(it) }
      lastRecordedEventId = params.event.id
      return OperationResult.Success(params.event.id)
    }
  }

  private class FakeGetArtifactSignedUrlUseCase : GetArtifactSignedUrlUseCase {
    var lastPath: String? = null
    override suspend fun invoke(params: GetArtifactSignedUrlUseCase.Params): String {
      lastPath = params.path
      return "https://signed.url/${params.path}"
    }
  }

  private class FakeLoadArtifactsUseCase(var artifacts: List<TrackerArtifact> = emptyList()) : LoadArtifactsUseCase {
    var lastParams: LoadArtifactsUseCase.Params? = null
    override suspend fun invoke(params: LoadArtifactsUseCase.Params): List<TrackerArtifact> {
      lastParams = params
      return artifacts
    }
  }

  private class FakeGetEventsUseCase(var events: List<TrackerEvent> = emptyList()) : GetEventsUseCase {
    var lastParams: GetEventsUseCase.Params? = null
    override suspend fun invoke(params: GetEventsUseCase.Params): List<TrackerEvent> {
      lastParams = params
      return events
    }
  }

  private lateinit var loadAppUseCase: FakeLoadJobApplicationUseCase
  private lateinit var loadCompaniesUseCase: FakeLoadCompaniesUseCase
  private lateinit var getEventsUseCase: FakeGetEventsUseCase
  private lateinit var updateStatusUseCase: FakeUpdateApplicationStatusUseCase
  private lateinit var recordEventUseCase: FakeRecordEventUseCase
  private lateinit var getSignedUrlUseCase: FakeGetArtifactSignedUrlUseCase
  private lateinit var loadArtifactsUseCase: FakeLoadArtifactsUseCase
  private lateinit var viewModel: JobApplicationDetailViewModel

  @BeforeTest
  fun setUp() {
    Dispatchers.setMain(testDispatcher)

    loadAppUseCase = FakeLoadJobApplicationUseCase(application = sampleApplication)
    loadCompaniesUseCase = FakeLoadCompaniesUseCase(companies = listOf(sampleCompany))
    getEventsUseCase = FakeGetEventsUseCase()
    updateStatusUseCase = FakeUpdateApplicationStatusUseCase(
      updatedApplication = sampleApplication.copy(status = TrackerStatus.INTERVIEW),
    )
    recordEventUseCase = FakeRecordEventUseCase()
    getSignedUrlUseCase = FakeGetArtifactSignedUrlUseCase()
    loadArtifactsUseCase = FakeLoadArtifactsUseCase()

    viewModel = JobApplicationDetailViewModel(
      loadApplicationUseCase = loadAppUseCase,
      loadCompaniesUseCase = loadCompaniesUseCase,
      getEventsUseCase = getEventsUseCase,
      updateStatusUseCase = updateStatusUseCase,
      recordEventUseCase = recordEventUseCase,
      getSignedUrlUseCase = getSignedUrlUseCase,
      loadArtifactsUseCase = loadArtifactsUseCase,
    )
  }

  @AfterTest
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun initialStateIsLoading(): Unit = runTest(testDispatcher) {
    val state = viewModel.uiState.value
    assertEquals(JobApplicationDetailUiState.Loading, state)
  }

  @Test
  fun loadIntentEmitsContentOnSuccess(): Unit = runTest(testDispatcher) {
    backgroundScope.launch { viewModel.uiState.collect() }

    viewModel.onIntent(JobApplicationDetailUiIntent.Load("app_1"))
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertIs<JobApplicationDetailUiState.Content>(state)
    assertEquals("Acme Corp", state.model.companyName)
    assertEquals("Staff Android Engineer", state.model.role)
    assertEquals(TrackerStatus.SUBMITTED, state.model.status)
    assertEquals(85, state.model.fitScore)
    assertTrue(state.model.timelineEvents.isNotEmpty())
    assertEquals(false, state.isUpdating)
  }

  @Test
  fun `given loaded content when refresh is requested then existing content stays visible`(): Unit =
    runTest(testDispatcher) {
      backgroundScope.launch { viewModel.uiState.collect() }

      viewModel.onIntent(JobApplicationDetailUiIntent.Load("app_1"))
      advanceUntilIdle()
      val previousState = assertIs<JobApplicationDetailUiState.Content>(viewModel.uiState.value)

      val refreshedApplication = sampleApplication.copy(
        company = "Updated Acme",
        role = "Principal Android Engineer",
      )
      val refreshedCompany = sampleCompany.copy(name = "Updated Acme")
      val refreshedEvent = Factory.createTrackerEvent(
        id = "event_refreshed",
        applicationId = "app_1",
        type = TrackerEventType.RECRUITER_SCREEN,
        createdAt = Instant.fromEpochMilliseconds(3000L),
      )
      val refreshedArtifact = TrackerArtifact(
        id = "artifact_refreshed",
        applicationId = "app_1",
        kind = dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifactKind.CV,
        filename = "refreshed-cv.pdf",
        contentType = "application/pdf",
        size = null,
        sha256 = null,
        storage = ArtifactStorage(bucket = "assets-bucket", path = "artifacts/app/refreshed-cv.pdf"),
        localPath = null,
        content = null,
        externalUrl = null,
        createdAt = Instant.fromEpochMilliseconds(3000L),
      )
      loadAppUseCase.application = refreshedApplication
      loadCompaniesUseCase.companies = listOf(refreshedCompany)
      getEventsUseCase.events = listOf(refreshedEvent)
      loadArtifactsUseCase.artifacts = listOf(refreshedArtifact)

      viewModel.onIntent(JobApplicationDetailUiIntent.Refresh)

      val refreshingState = assertIs<JobApplicationDetailUiState.Content>(viewModel.uiState.value)
      assertEquals(previousState.model, refreshingState.model)
      assertTrue(refreshingState.isRefreshing)

      advanceUntilIdle()

      val refreshedState = assertIs<JobApplicationDetailUiState.Content>(viewModel.uiState.value)
      assertEquals("Principal Android Engineer", refreshedState.model.role)
      assertEquals(refreshedCompany, refreshedState.model.company)
      assertTrue(refreshedState.model.timelineEvents.any { it.id == refreshedEvent.id })
      assertEquals(listOf(refreshedArtifact), refreshedState.model.artifacts)
      assertEquals(false, refreshedState.isRefreshing)
      assertEquals("app_1", loadAppUseCase.lastParams?.id)
      assertEquals(true, loadCompaniesUseCase.lastParams?.forceRefresh)
      assertEquals("app_1", getEventsUseCase.lastParams?.applicationId)
      assertEquals("app_1", loadArtifactsUseCase.lastParams?.applicationId)
    }

  @Test
  fun loadIntentEmitsErrorWhenNotFound(): Unit = runTest(testDispatcher) {
    backgroundScope.launch { viewModel.uiState.collect() }

    viewModel.onIntent(JobApplicationDetailUiIntent.Load("non_existent"))
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertIs<JobApplicationDetailUiState.Error>(state)
    assertEquals("Application not found", state.message)
  }

  @Test
  fun updateStatusIntentUpdatesModel(): Unit = runTest(testDispatcher) {
    backgroundScope.launch { viewModel.uiState.collect() }

    viewModel.onIntent(JobApplicationDetailUiIntent.Load("app_1"))
    advanceUntilIdle()

    viewModel.onIntent(
      JobApplicationDetailUiIntent.UpdateStatus(
        newStatus = TrackerStatus.INTERVIEW,
        date = null,
        note = "Passed screening",
      ),
    )
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertIs<JobApplicationDetailUiState.Content>(state)
    assertEquals(TrackerStatus.INTERVIEW, state.model.status)
    assertEquals("Interview", state.model.statusDisplayText)
    assertEquals(TrackerStatus.INTERVIEW, updateStatusUseCase.lastParams?.status)
    assertEquals("Passed screening", updateStatusUseCase.lastParams?.note)
  }

  @Test
  fun updateStatusIntentFailureEmitsErrorWithoutThrowing(): Unit = runTest(testDispatcher) {
    backgroundScope.launch { viewModel.uiState.collect() }

    viewModel.onIntent(JobApplicationDetailUiIntent.Load("app_1"))
    advanceUntilIdle()

    updateStatusUseCase.failureMessage = "PERMISSION_DENIED: invalid location field"
    viewModel.onIntent(
      JobApplicationDetailUiIntent.UpdateStatus(
        newStatus = TrackerStatus.INTERVIEW,
        date = null,
        note = "Should fail explicitly",
      ),
    )
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertIs<JobApplicationDetailUiState.Error>(state)
    assertEquals("PERMISSION_DENIED: invalid location field", state.message)
  }

  @Test
  fun recordEventIntentAppendsTimelineEvent(): Unit = runTest(testDispatcher) {
    backgroundScope.launch { viewModel.uiState.collect() }

    viewModel.onIntent(JobApplicationDetailUiIntent.Load("app_1"))
    advanceUntilIdle()

    val initialEventCount = (viewModel.uiState.value as JobApplicationDetailUiState.Content).model.timelineEvents.size

    viewModel.onIntent(
      JobApplicationDetailUiIntent.RecordEvent(
        type = TrackerEventType.RECRUITER_SCREEN,
        notes = "Screen went very well",
      ),
    )
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertIs<JobApplicationDetailUiState.Content>(state)
    assertEquals(initialEventCount + 1, state.model.timelineEvents.size)
    assertTrue(recordEventUseCase.lastRecordedEventId != null)
  }

  @Test
  fun `given a cloud artifact when opening it then emit the resolved PDF URL`(): Unit = runTest(testDispatcher) {
    backgroundScope.launch { viewModel.uiState.collect() }
    loadArtifactsUseCase.artifacts = listOf(
      TrackerArtifact(
        id = "artifact_1",
        applicationId = "app_1",
        kind = dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifactKind.CV,
        filename = "cv.pdf",
        contentType = "application/pdf",
        size = null,
        sha256 = null,
        storage = ArtifactStorage(bucket = "assets-bucket", path = "artifacts/app/cv.pdf"),
        localPath = "/server-only/path/cv.pdf",
        content = null,
        externalUrl = "gs://assets-bucket/artifacts/app/rendered/cv.pdf",
        createdAt = Instant.fromEpochMilliseconds(1000L),
      ),
    )

    viewModel.onIntent(JobApplicationDetailUiIntent.Load("app_1"))
    advanceUntilIdle()
    viewModel.onIntent(JobApplicationDetailUiIntent.OpenArtifact("artifact_1"))
    advanceUntilIdle()

    assertEquals("gs://assets-bucket/artifacts/app/rendered/cv.pdf", getSignedUrlUseCase.lastPath)
    assertEquals(
      "https://signed.url/gs://assets-bucket/artifacts/app/rendered/cv.pdf",
      viewModel.artifactUrlsToOpen.first(),
    )
  }

  @Test
  fun clickBackIntentEmitsNavigateBack(): Unit = runTest(testDispatcher) {
    backgroundScope.launch { viewModel.uiState.collect() }

    viewModel.onIntent(JobApplicationDetailUiIntent.ClickBack)
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertEquals(JobApplicationDetailUiState.NavigateBack, state)
  }
}
