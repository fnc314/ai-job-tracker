package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.sync

import dev.fnc314.aijobtracker.frontend.core.data.factory.Factory
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus
import dev.fnc314.aijobtracker.frontend.core.data.sync.SyncTaskResult
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.LocalJobApplicationsListDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.repository.JobApplicationsListRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.time.Instant

class ApplicationsBackgroundSyncTaskTest {

  internal class FakeLocalDataSource(initial: List<JobApplication>) : LocalJobApplicationsListDataSource {
    var applications = initial

    override suspend fun getJobApplications(): List<JobApplication> = applications
    override fun observeJobApplications(): Flow<List<JobApplication>> = flowOf(applications)

    override suspend fun saveJobApplications(applications: List<JobApplication>) {
      this.applications = applications
    }

    override suspend fun clearAndSaveJobApplications(applications: List<JobApplication>) {
      this.applications = applications
    }
  }

  private class FakeRepository(
    private val localDataSource: FakeLocalDataSource,
    var result: OperationResult<List<JobApplication>>,
  ) : JobApplicationsListRepository {
    var forceRefreshValues = emptyList<Boolean>()
    var thrownFailure: Exception? = null

    override suspend operator fun invoke(forceRefresh: Boolean): OperationResult<List<JobApplication>> {
      forceRefreshValues = forceRefreshValues + forceRefresh
      thrownFailure?.let { throw it }
      if (result is OperationResult.Success) {
        localDataSource.clearAndSaveJobApplications((result as OperationResult.Success).value)
      }
      return result
    }

    override fun observeApplications(): Flow<List<JobApplication>> = flowOf(localDataSource.applications)
  }

  private suspend fun syncResult(previous: JobApplication, fresh: List<JobApplication>): SyncTaskResult {
    val local = FakeLocalDataSource(listOf(previous))
    val repository = FakeRepository(local, OperationResult.Success(fresh))
    val task = ApplicationsBackgroundSyncTask(repository, local)
    val result = task.sync(forceRefresh = true)
    return assertIs<OperationResult.Success<SyncTaskResult>>(result).value
  }

  @Test
  fun `given same id status and update time when repository returns changed metadata then delta is false`() = runTest {
    val previous = Factory.createJobApplication(
      id = "app-1",
      company = "Old Company",
      status = TrackerStatus.SUBMITTED,
      updatedAt = Instant.parse("2026-12-01T12:00:00Z"),
    )
    val local = FakeLocalDataSource(listOf(previous))
    val repository = FakeRepository(
      localDataSource = local,
      result = OperationResult.Success(listOf(previous.copy(company = "Renamed Company"))),
    )
    val task = ApplicationsBackgroundSyncTask(repository, local)

    val result = task.sync(forceRefresh = false)

    assertIs<OperationResult.Success<SyncTaskResult>>(result)
    assertEquals(SyncTaskResult(itemCount = 1, hasDelta = false), result.value)
    assertEquals(listOf(true), repository.forceRefreshValues)
  }

  @Test
  fun `given a new application id when sync completes then delta is true`() = runTest {
    val previous = Factory.createJobApplication(
      id = "app-1",
      company = "Acme",
      status = TrackerStatus.SUBMITTED,
      updatedAt = Instant.parse("2026-12-01T12:00:00Z"),
    )
    val local = FakeLocalDataSource(listOf(previous))
    val repository = FakeRepository(
      localDataSource = local,
      result = OperationResult.Success(
        listOf(previous, Factory.createJobApplication(id = "app-2", company = "New Co")),
      ),
    )
    val task = ApplicationsBackgroundSyncTask(repository, local)

    val result = task.sync(forceRefresh = true)

    assertIs<OperationResult.Success<SyncTaskResult>>(result)
    assertEquals(SyncTaskResult(itemCount = 2, hasDelta = true), result.value)
  }

  @Test
  fun `given a changed status or update time when comparing snapshots then delta is true`() = runTest {
    val previous = Factory.createJobApplication(
      id = "app-1",
      company = "Acme",
      status = TrackerStatus.SUBMITTED,
      updatedAt = Instant.parse("2026-12-01T12:00:00Z"),
    )

    val statusChanged = syncResult(previous, listOf(previous.copy(status = TrackerStatus.INTERVIEW)))
    val updateTimeChanged = syncResult(
      previous,
      listOf(previous.copy(updatedAt = Instant.parse("2026-12-02T12:00:00Z"))),
    )

    assertEquals(true, statusChanged.hasDelta)
    assertEquals(true, updateTimeChanged.hasDelta)
  }

  @Test
  fun `given a failed repository result when sync runs then failure is returned`() = runTest {
    val local = FakeLocalDataSource(emptyList())
    val repository = FakeRepository(local, OperationResult.Failure("Remote unavailable"))
    val task = ApplicationsBackgroundSyncTask(repository, local)

    val result = task.sync(forceRefresh = true)

    assertIs<OperationResult.Failure>(result)
    assertEquals("Remote unavailable", result.message)
  }

  @Test
  fun `given repository cancellation when sync runs then cancellation is rethrown`() = runTest {
    val local = FakeLocalDataSource(emptyList())
    val repository = FakeRepository(local, OperationResult.Success(emptyList())).apply {
      thrownFailure = CancellationException("cancelled")
    }
    val task = ApplicationsBackgroundSyncTask(repository, local)

    assertFailsWith<CancellationException> { task.sync(forceRefresh = true) }
  }
}
