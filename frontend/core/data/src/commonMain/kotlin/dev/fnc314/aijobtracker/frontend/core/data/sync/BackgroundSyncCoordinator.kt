package dev.fnc314.aijobtracker.frontend.core.data.sync

import dev.fnc314.aijobtracker.frontend.core.auth.AuthTokenProvider
import dev.fnc314.aijobtracker.frontend.core.data.cache.CacheFreshnessTracker
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettingsRepository
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

/**
 * Coordinates authenticated, deduplicated background cache synchronization across all registered
 * [BackgroundSyncTask] units.
 *
 * Enforces single-flight execution via a [Mutex], skips cleanly when background sync is disabled or
 * the user is unauthenticated, runs primary tasks first, and gates [BackgroundSyncTask.runOnlyOnDelta]
 * tasks (such as company directory totals) on whether primary tasks observed a remote change.
 *
 * @property authTokenProvider Provider used to verify an active authenticated session before syncing.
 * @property appSettingsRepository Source of user background sync preferences.
 * @property cacheFreshness Shared persisted freshness tracker consulted before non-forced syncs.
 * @property tasks Ordered list of pluggable [BackgroundSyncTask] units to execute.
 * @property clock Time source for [SyncReport.completedAt].
 */
public class BackgroundSyncCoordinator(
  private val authTokenProvider: AuthTokenProvider,
  private val appSettingsRepository: AppSettingsRepository,
  private val cacheFreshness: CacheFreshnessTracker,
  private val tasks: List<BackgroundSyncTask>,
  private val clock: Clock,
) {

  private val mutex = Mutex()
  private val _status = MutableStateFlow<SyncStatus>(SyncStatus.Idle)

  /**
   * Hot observable stream reflecting the current synchronization lifecycle state.
   */
  public val status: StateFlow<SyncStatus> = _status.asStateFlow()

  /**
   * Runs a coordinated synchronization pass for [trigger].
   *
   * Callers pattern-match the returned [OperationResult] directly without `try`/`catch`.
   *
   * @param trigger Origin of the synchronization request.
   * @param forceRefresh When `true`, bypasses TTL freshness checks on eligible tasks.
   * @return [OperationResult.Success] with a [SyncReport] when at least one task succeeded or all
   *   tasks were cleanly skipped; [OperationResult.Failure] when all attempted tasks failed.
   */
  public suspend fun sync(
    trigger: SyncTrigger,
    forceRefresh: Boolean = trigger == SyncTrigger.MANUAL || trigger == SyncTrigger.PUSH_NOTIFICATION,
  ): OperationResult<SyncReport> = mutex.withLock {
    if (trigger != SyncTrigger.MANUAL && !appSettingsRepository.settings.value.backgroundSyncEnabled) {
      val report = SyncReport(
        trigger = trigger,
        completedAt = clock.now(),
        skippedDisabled = true,
      )
      _status.value = SyncStatus.Succeeded(report)
      AppLogger.d(TAG) { "Background sync skipped (disabled in settings) trigger=$trigger" }
      return@withLock OperationResult.Success(report)
    }

    val token = authTokenProvider.getIdToken()
    if (token.isNullOrBlank()) {
      val report = SyncReport(
        trigger = trigger,
        completedAt = clock.now(),
        skippedUnauthenticated = true,
      )
      _status.value = SyncStatus.Succeeded(report)
      AppLogger.d(TAG) { "Background sync skipped (unauthenticated) trigger=$trigger" }
      return@withLock OperationResult.Success(report)
    }

    _status.value = SyncStatus.Syncing(trigger)
    AppLogger.d(TAG) { "Starting sync trigger=$trigger forceRefresh=$forceRefresh tasks=${tasks.size}" }

    val primaryTasks = tasks.filterNot { it.runOnlyOnDelta }
    val deltaTasks = tasks.filter { it.runOnlyOnDelta }
    val outcomes = mutableListOf<SyncTaskOutcome>()

    var anyDeltaDetected = false
    for (task in primaryTasks) {
      val outcome = executeTask(task = task, forceRefresh = forceRefresh)
      outcomes.add(outcome)
      if (outcome.hasDelta) {
        anyDeltaDetected = true
      }
    }

    for (task in deltaTasks) {
      val shouldRunDeltaTask = anyDeltaDetected || trigger == SyncTrigger.MANUAL
      val outcome = if (!shouldRunDeltaTask) {
        SyncTaskOutcome(
          taskName = task.name,
          itemCount = 0,
          hasDelta = false,
          skipped = true,
          succeeded = true,
        )
      } else {
        executeTask(task = task, forceRefresh = true)
      }
      outcomes.add(outcome)
    }

    buildFinalResult(trigger = trigger, outcomes = outcomes)
  }

  private suspend fun executeTask(task: BackgroundSyncTask, forceRefresh: Boolean): SyncTaskOutcome {
    if (!forceRefresh && cacheFreshness.isFresh(task.cacheKey, task.minInterval)) {
      return SyncTaskOutcome(
        taskName = task.name,
        itemCount = 0,
        hasDelta = false,
        skipped = true,
        succeeded = true,
      )
    }

    return when (val result = task.sync(forceRefresh = true)) {
      is OperationResult.Success -> {
        SyncTaskOutcome(
          taskName = task.name,
          itemCount = result.value.itemCount,
          hasDelta = result.value.hasDelta,
          skipped = false,
          succeeded = true,
        )
      }

      is OperationResult.Failure -> {
        val cause = result.cause
        if (cause != null) {
          AppLogger.e(TAG, cause) { "Sync task '${task.name}' failed: ${result.message}" }
        } else {
          AppLogger.e(TAG) { "Sync task '${task.name}' failed: ${result.message}" }
        }
        SyncTaskOutcome(
          taskName = task.name,
          itemCount = 0,
          hasDelta = false,
          skipped = false,
          succeeded = false,
          errorMessage = result.message,
        )
      }
    }
  }

  private fun buildFinalResult(trigger: SyncTrigger, outcomes: List<SyncTaskOutcome>): OperationResult<SyncReport> {
    val report = SyncReport(
      trigger = trigger,
      completedAt = clock.now(),
      outcomes = outcomes,
    )
    val attempted = outcomes.filterNot { it.skipped }
    val allAttemptedFailed = attempted.isNotEmpty() && attempted.none { it.succeeded }
    return if (allAttemptedFailed) {
      val message = attempted.mapNotNull { it.errorMessage }.joinToString("; ")
        .ifBlank { "Background sync failed" }
      _status.value = SyncStatus.Failed(message = message, lastReport = report)
      OperationResult.Failure(message = message)
    } else {
      _status.value = SyncStatus.Succeeded(report)
      OperationResult.Success(report)
    }
  }

  private companion object {
    private const val TAG = "BackgroundSyncCoord"
  }
}
