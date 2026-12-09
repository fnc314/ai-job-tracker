package dev.fnc314.aijobtracker.frontend.core.data.sync

import dev.fnc314.aijobtracker.frontend.core.auth.AuthTokenProvider
import dev.fnc314.aijobtracker.frontend.core.data.cache.CacheFreshnessTracker
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettings
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettingsRepository
import dev.fnc314.aijobtracker.frontend.core.data.settings.SettingsStorage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

internal class BackgroundSyncCoordinatorTest {

  private class InMemorySettingsStorage : SettingsStorage {
    private val map = mutableMapOf<String, String>()
    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String) {
      map[key] = value
    }
  }

  private class MutableClock(var current: Instant = Instant.parse("2026-12-08T12:00:00Z")) : Clock {
    override fun now(): Instant = current
  }

  private class FakeAuthTokenProvider(var token: String? = "valid-token") : AuthTokenProvider {
    override suspend fun getIdToken(forceRefresh: Boolean): String? = token
  }

  private class FakeSyncTask(
    override val name: String,
    override val cacheKey: String,
    override val minInterval: Duration = 5.minutes,
    override val runOnlyOnDelta: Boolean = false,
    var result: OperationResult<SyncTaskResult> =
      OperationResult.Success(SyncTaskResult(itemCount = 5, hasDelta = false)),
    var entered: CompletableDeferred<Unit>? = null,
    var gate: CompletableDeferred<Unit>? = null,
  ) : BackgroundSyncTask {
    var callCount: Int = 0

    override suspend fun sync(forceRefresh: Boolean): OperationResult<SyncTaskResult> {
      callCount++
      entered?.complete(Unit)
      gate?.await()
      return result
    }
  }

  @Test
  fun skipsCleanlyWhenUnauthenticated() = runTest {
    val storage = InMemorySettingsStorage()
    val clock = MutableClock()
    val task = FakeSyncTask(name = "applications", cacheKey = CacheFreshnessTracker.KEY_APPLICATIONS_LIST)
    val coordinator = BackgroundSyncCoordinator(
      authTokenProvider = FakeAuthTokenProvider(token = null),
      appSettingsRepository = AppSettingsRepository(storage),
      cacheFreshness = CacheFreshnessTracker(storage, clock),
      tasks = listOf(task),
      clock = clock,
    )

    val result = coordinator.sync(SyncTrigger.PERIODIC)
    assertIs<OperationResult.Success<SyncReport>>(result)
    assertTrue(result.value.skippedUnauthenticated)
    assertEquals(0, task.callCount)
  }

  @Test
  fun skipsPeriodicSyncWhenDisabledInSettingsButAllowsManual() = runTest {
    val storage = InMemorySettingsStorage()
    val settingsRepo = AppSettingsRepository(storage).apply {
      updateSettings(AppSettings(backgroundSyncEnabled = false))
    }
    val clock = MutableClock()
    val task = FakeSyncTask(name = "applications", cacheKey = CacheFreshnessTracker.KEY_APPLICATIONS_LIST)
    val coordinator = BackgroundSyncCoordinator(
      authTokenProvider = FakeAuthTokenProvider(),
      appSettingsRepository = settingsRepo,
      cacheFreshness = CacheFreshnessTracker(storage, clock),
      tasks = listOf(task),
      clock = clock,
    )

    val periodic = coordinator.sync(SyncTrigger.PERIODIC)
    assertIs<OperationResult.Success<SyncReport>>(periodic)
    assertTrue(periodic.value.skippedDisabled)
    assertEquals(0, task.callCount)

    val manual = coordinator.sync(SyncTrigger.MANUAL)
    assertIs<OperationResult.Success<SyncReport>>(manual)
    assertFalse(manual.value.skippedDisabled)
    assertEquals(1, task.callCount)
  }

  @Test
  fun deltaGatedCompaniesTaskRunsOnlyWhenApplicationsReportDelta() = runTest {
    val storage = InMemorySettingsStorage()
    val clock = MutableClock()
    val appsTask = FakeSyncTask(
      name = "applications",
      cacheKey = CacheFreshnessTracker.KEY_APPLICATIONS_LIST,
      result = OperationResult.Success(SyncTaskResult(itemCount = 10, hasDelta = false)),
    )
    val companiesTask = FakeSyncTask(
      name = "companies",
      cacheKey = CacheFreshnessTracker.KEY_COMPANIES_LIST,
      runOnlyOnDelta = true,
      result = OperationResult.Success(SyncTaskResult(itemCount = 4, hasDelta = true)),
    )
    val coordinator = BackgroundSyncCoordinator(
      authTokenProvider = FakeAuthTokenProvider(),
      appSettingsRepository = AppSettingsRepository(storage),
      cacheFreshness = CacheFreshnessTracker(storage, clock),
      tasks = listOf(appsTask, companiesTask),
      clock = clock,
    )

    // No delta -> companies skipped
    val first = coordinator.sync(SyncTrigger.PERIODIC, forceRefresh = true)
    assertIs<OperationResult.Success<SyncReport>>(first)
    assertEquals(1, appsTask.callCount)
    assertEquals(0, companiesTask.callCount)
    assertTrue(first.value.outcomes.last().skipped)

    // Delta detected -> companies executes
    appsTask.result = OperationResult.Success(SyncTaskResult(itemCount = 11, hasDelta = true))
    val second = coordinator.sync(SyncTrigger.PERIODIC, forceRefresh = true)
    assertIs<OperationResult.Success<SyncReport>>(second)
    assertEquals(2, appsTask.callCount)
    assertEquals(1, companiesTask.callCount)
    assertFalse(second.value.outcomes.last().skipped)
  }

  @Test
  fun returnsFailureAndUpdatesStatusWhenAllAttemptedTasksFail() = runTest {
    val storage = InMemorySettingsStorage()
    val clock = MutableClock()
    val failingTask = FakeSyncTask(
      name = "applications",
      cacheKey = CacheFreshnessTracker.KEY_APPLICATIONS_LIST,
      result = OperationResult.Failure("Firestore unavailable"),
    )
    val coordinator = BackgroundSyncCoordinator(
      authTokenProvider = FakeAuthTokenProvider(),
      appSettingsRepository = AppSettingsRepository(storage),
      cacheFreshness = CacheFreshnessTracker(storage, clock),
      tasks = listOf(failingTask),
      clock = clock,
    )

    val result = coordinator.sync(SyncTrigger.PUSH_NOTIFICATION)
    assertIs<OperationResult.Failure>(result)
    assertEquals("Firestore unavailable", result.message)
    assertIs<SyncStatus.Failed>(coordinator.status.value)
  }

  @Test
  fun mutexSerializesConcurrentSyncCalls() = runTest {
    val storage = InMemorySettingsStorage()
    val clock = MutableClock()
    val freshness = CacheFreshnessTracker(storage, clock)
    val entered = CompletableDeferred<Unit>()
    val gate = CompletableDeferred<Unit>()
    val task = FakeSyncTask(
      name = "applications",
      cacheKey = CacheFreshnessTracker.KEY_APPLICATIONS_LIST,
      entered = entered,
      gate = gate,
    )
    val coordinator = BackgroundSyncCoordinator(
      authTokenProvider = FakeAuthTokenProvider(),
      appSettingsRepository = AppSettingsRepository(storage),
      cacheFreshness = freshness,
      tasks = listOf(task),
      clock = clock,
    )

    val firstJob = async { coordinator.sync(SyncTrigger.PERIODIC) }
    val secondJob = async { coordinator.sync(SyncTrigger.APP_FOREGROUND) }
    entered.await()
    freshness.markFresh(CacheFreshnessTracker.KEY_APPLICATIONS_LIST)
    gate.complete(Unit)

    assertIs<OperationResult.Success<SyncReport>>(firstJob.await())
    assertIs<OperationResult.Success<SyncReport>>(secondJob.await())
    assertEquals(1, task.callCount)
  }
}
