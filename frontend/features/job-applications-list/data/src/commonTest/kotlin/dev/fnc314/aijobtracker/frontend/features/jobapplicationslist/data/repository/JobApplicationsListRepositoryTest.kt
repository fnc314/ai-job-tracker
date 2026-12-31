package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.repository

import dev.fnc314.aijobtracker.frontend.core.data.cache.CacheFreshnessTracker
import dev.fnc314.aijobtracker.frontend.core.data.factory.Factory
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.settings.SettingsStorage
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.repository.impl.JobApplicationsListRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.LocalJobApplicationsListDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.RemoteJobApplicationsListDataSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class JobApplicationsListRepositoryTest {

  private class InMemorySettingsStorage : SettingsStorage {
    private val map = mutableMapOf<String, String>()
    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String) {
      map[key] = value
    }
  }

  private fun createFreshness(clock: Clock = MutableClock()): CacheFreshnessTracker =
    CacheFreshnessTracker(InMemorySettingsStorage(), clock)

  private class MutableClock(var current: Instant = Instant.parse("2026-12-08T12:00:00Z")) : Clock {
    override fun now(): Instant = current
    fun advanceBy(duration: Duration) {
      current += duration
    }
  }

  internal class FakeLocalJobApplicationsListDataSource : LocalJobApplicationsListDataSource {
    var applications = mutableListOf<JobApplication>()
    var clearAndSaveCalled = false
    val observedApplications = MutableStateFlow<List<JobApplication>>(emptyList())

    override suspend fun getJobApplications(): List<JobApplication> = applications.toList()
    override fun observeJobApplications(): Flow<List<JobApplication>> = observedApplications

    override suspend fun saveJobApplications(applications: List<JobApplication>) {
      this.applications.clear()
      this.applications.addAll(applications)
      observedApplications.value = applications.toList()
    }

    override suspend fun clearAndSaveJobApplications(applications: List<JobApplication>) {
      clearAndSaveCalled = true
      this.applications.clear()
      this.applications.addAll(applications)
      observedApplications.value = applications.toList()
    }
  }

  @Test
  fun `given local updates when observed then repository delegates the flow`() = runTest {
    val local = FakeLocalJobApplicationsListDataSource()
    val repository = JobApplicationsListRepositoryImpl(
      FakeRemoteJobApplicationsListDataSource(),
      local,
      createFreshness(),
    )
    val expected = listOf(Factory.createJobApplication(id = "live-app", company = "LiveCo"))

    local.observedApplications.value = expected

    assertEquals(expected, repository.observeApplications().first())
  }

  internal class FakeRemoteJobApplicationsListDataSource : RemoteJobApplicationsListDataSource {
    var remoteApps = listOf(
      Factory.createJobApplication(id = "app-1", company = "Google"),
      Factory.createJobApplication(id = "app-2", company = "Apple"),
    )
    var shouldFail = false
    var callCount = 0

    override suspend operator fun invoke(): List<JobApplication> {
      callCount++
      if (shouldFail) {
        error("Firestore unreachable")
      }
      return remoteApps
    }
  }

  @Test
  fun testRepositoryImpl_ReturnsLocalCacheWhenFresh() = runTest {
    val clock = MutableClock()
    val freshness = createFreshness(clock).apply {
      markFresh(CacheFreshnessTracker.KEY_APPLICATIONS_LIST)
    }
    val local = FakeLocalJobApplicationsListDataSource().apply {
      applications.add(Factory.createJobApplication(id = "local-1", company = "LocalCo"))
    }
    val remote = FakeRemoteJobApplicationsListDataSource()
    val repo = JobApplicationsListRepositoryImpl(remote, local, freshness)

    val result = repo(forceRefresh = false)
    assertIs<OperationResult.Success<List<JobApplication>>>(result)
    assertEquals(1, result.value.size)
    assertEquals("local-1", result.value.first().id)
    assertEquals(0, remote.callCount)
  }

  @Test
  fun testRepositoryImpl_RefreshesFromRemoteWhenCacheIsStaleOrCold() = runTest {
    val clock = MutableClock()
    val freshness = createFreshness(clock)
    val local = FakeLocalJobApplicationsListDataSource().apply {
      applications.add(Factory.createJobApplication(id = "stale-local", company = "StaleCo"))
    }
    val remote = FakeRemoteJobApplicationsListDataSource()
    val repo = JobApplicationsListRepositoryImpl(remote, local, freshness)

    // Cold cache (not marked fresh): fetches remote and replaces local rows
    val first = repo(forceRefresh = false)
    assertIs<OperationResult.Success<List<JobApplication>>>(first)
    assertEquals(2, first.value.size)
    assertEquals("app-1", first.value.first().id)
    assertEquals(1, remote.callCount)
    assertEquals(true, local.clearAndSaveCalled)

    // Within TTL: serves local cache without hitting remote again
    clock.advanceBy(2.minutes)
    remote.remoteApps = listOf(Factory.createJobApplication(id = "app-3", company = "NewCo"))
    val second = repo(forceRefresh = false)
    assertIs<OperationResult.Success<List<JobApplication>>>(second)
    assertEquals(2, second.value.size)
    assertEquals(1, remote.callCount)

    // After TTL expiration: re-fetches remote and updates local cache
    clock.advanceBy(5.minutes)
    val third = repo(forceRefresh = false)
    assertIs<OperationResult.Success<List<JobApplication>>>(third)
    assertEquals(1, third.value.size)
    assertEquals("app-3", third.value.first().id)
    assertEquals(2, remote.callCount)
  }

  @Test
  fun testRepositoryImpl_FetchesRemoteAndCachesWhenLocalEmpty() = runTest {
    val freshness = createFreshness()
    val local = FakeLocalJobApplicationsListDataSource()
    val remote = FakeRemoteJobApplicationsListDataSource()
    val repo = JobApplicationsListRepositoryImpl(remote, local, freshness)

    val result = repo(forceRefresh = false)
    assertIs<OperationResult.Success<List<JobApplication>>>(result)
    assertEquals(2, result.value.size)
    assertEquals(2, local.applications.size)
    assertEquals("app-1", local.applications.first().id)
  }

  @Test
  fun testRepositoryImpl_HandlesEmptyRemote() = runTest {
    val freshness = createFreshness()
    val local = FakeLocalJobApplicationsListDataSource()
    val remote = FakeRemoteJobApplicationsListDataSource().apply { remoteApps = emptyList() }
    val repo = JobApplicationsListRepositoryImpl(remote, local, freshness)

    val result = repo(forceRefresh = false)
    assertIs<OperationResult.Success<List<JobApplication>>>(result)
    assertEquals(0, result.value.size)
    assertEquals(0, local.applications.size)
  }

  @Test
  fun testRepositoryImpl_ForceRefreshFetchesRemoteAndClearsLocal() = runTest {
    val freshness = createFreshness().apply {
      markFresh(CacheFreshnessTracker.KEY_APPLICATIONS_LIST)
    }
    val local = FakeLocalJobApplicationsListDataSource().apply {
      applications.add(Factory.createJobApplication(id = "old-local", company = "OldCo"))
    }
    val remote = FakeRemoteJobApplicationsListDataSource()
    val repo = JobApplicationsListRepositoryImpl(remote, local, freshness)

    val result = repo(forceRefresh = true)
    assertIs<OperationResult.Success<List<JobApplication>>>(result)
    assertEquals(2, result.value.size)
    assertEquals("app-1", result.value.first().id)
    assertEquals(2, local.applications.size)
    assertEquals("app-1", local.applications.first().id)
    assertEquals(true, local.clearAndSaveCalled)
  }

  @Test
  fun testRepositoryImpl_ForceRefreshReturnsExplicitFailureWhenRemoteFails() = runTest {
    val freshness = createFreshness()
    val local = FakeLocalJobApplicationsListDataSource().apply {
      applications.add(Factory.createJobApplication(id = "stale-local", company = "StaleCo"))
    }
    val remote = FakeRemoteJobApplicationsListDataSource().apply { shouldFail = true }
    val repo = JobApplicationsListRepositoryImpl(remote, local, freshness)

    val result = repo(forceRefresh = true)
    assertIs<OperationResult.Failure>(result)
    assertEquals("Firestore unreachable", result.message)
  }
}
