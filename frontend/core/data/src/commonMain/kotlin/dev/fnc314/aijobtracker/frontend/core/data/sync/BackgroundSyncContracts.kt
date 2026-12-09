package dev.fnc314.aijobtracker.frontend.core.data.sync

import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Origin of a background or foreground cache synchronization run.
 */
public enum class SyncTrigger {
  /** Scheduled periodic background wakeup (WorkManager, BGAppRefreshTask, timer). */
  PERIODIC,

  /** Push notification wakeup (FCM on Android, silent APNs push on iOS). */
  PUSH_NOTIFICATION,

  /** App returned to foreground, window gained focus, or browser tab became visible/online. */
  APP_FOREGROUND,

  /** Explicit user-initiated synchronization (for example pull-to-refresh). */
  MANUAL,
}

/**
 * Scheduling policy governing periodic background cache refreshes across platforms.
 *
 * @property interval Desired interval between periodic background sync runs.
 * @property requireUnmeteredNetwork Whether periodic sync should wait for Wi-Fi / unmetered connectivity.
 * @property requireBatteryNotLow Whether periodic sync should defer when device battery is low.
 */
public data class SyncSchedulePolicy(
  public val interval: Duration = defaultBackgroundSyncIntervalMinutes().minutes,
  public val requireUnmeteredNetwork: Boolean = false,
  public val requireBatteryNotLow: Boolean = true,
)

/**
 * Output of a single [BackgroundSyncTask] execution.
 *
 * @property itemCount Number of records synchronized from remote storage.
 * @property hasDelta True when the synced snapshot differed from the previously cached local snapshot.
 */
public data class SyncTaskResult(public val itemCount: Int, public val hasDelta: Boolean)

/**
 * Per-task audit entry recorded inside a [SyncReport].
 *
 * @property taskName Human-readable task identifier.
 * @property itemCount Number of synchronized items (`0` when skipped or failed).
 * @property hasDelta Whether the task observed a data change compared to cached state.
 * @property skipped True when the task was intentionally skipped (fresh TTL or no upstream delta).
 * @property succeeded True when the task completed or skipped without error.
 * @property errorMessage Failure explanation when [succeeded] is false.
 */
public data class SyncTaskOutcome(
  public val taskName: String,
  public val itemCount: Int,
  public val hasDelta: Boolean,
  public val skipped: Boolean,
  public val succeeded: Boolean,
  public val errorMessage: String? = null,
)

/**
 * Aggregate report summarizing a single [BackgroundSyncCoordinator.sync] pass.
 *
 * @property trigger The [SyncTrigger] that initiated this run.
 * @property completedAt Timestamp when the sync pass completed.
 * @property skippedUnauthenticated True when the run exited early because no active auth session exists.
 * @property skippedDisabled True when background sync is disabled in user settings.
 * @property outcomes Per-task execution results in execution order.
 */
public data class SyncReport(
  public val trigger: SyncTrigger,
  public val completedAt: Instant,
  public val skippedUnauthenticated: Boolean = false,
  public val skippedDisabled: Boolean = false,
  public val outcomes: List<SyncTaskOutcome> = emptyList(),
)

/**
 * Observable lifecycle state exposed by [BackgroundSyncCoordinator].
 */
public sealed interface SyncStatus {
  /** No synchronization pass has executed yet in this process. */
  public data object Idle : SyncStatus

  /**
   * A synchronization pass is actively running.
   *
   * @property trigger Origin of the active sync run.
   */
  public data class Syncing(public val trigger: SyncTrigger) : SyncStatus

  /**
   * The most recent synchronization pass completed without full failure.
   *
   * @property report Summary of the completed pass.
   */
  public data class Succeeded(public val report: SyncReport) : SyncStatus

  /**
   * The most recent synchronization pass failed across all attempted tasks.
   *
   * @property message Human-readable error summary.
   * @property lastReport Partial report containing per-task error details.
   */
  public data class Failed(public val message: String, public val lastReport: SyncReport) : SyncStatus
}

/**
 * Pluggable feature-layer synchronization unit registered into [BackgroundSyncCoordinator].
 *
 * Feature data modules implement this contract so `core:data` never depends on feature modules.
 */
public interface BackgroundSyncTask {
  /** Logical identifier for logging and [SyncTaskOutcome] reporting. */
  public val name: String

  /** Logical freshness key checked in [dev.fnc314.aijobtracker.frontend.core.data.cache.CacheFreshnessTracker]. */
  public val cacheKey: String

  /** Minimum freshness TTL before periodic/foreground triggers re-fetch this task. */
  public val minInterval: Duration

  /**
   * When `true`, this task runs during background passes only if a primary task detected a data delta
   * (or when [SyncTrigger.MANUAL] is explicitly requested).
   */
  public val runOnlyOnDelta: Boolean
    get() = false

  /**
   * Executes remote synchronization and updates the feature's local cache.
   *
   * @param forceRefresh When `true`, bypasses freshness checks and fetches from remote storage.
   * @return Explicit [OperationResult] reporting [SyncTaskResult] or failure details.
   */
  public suspend fun sync(forceRefresh: Boolean): OperationResult<SyncTaskResult>
}

/**
 * Platform-specific background synchronization scheduler contract.
 *
 * Implemented via `WorkManager` on Android, `BGTaskScheduler` on iOS, supervised coroutine loops on
 * Desktop JVM, and Page Visibility / online / interval listeners on Web JS & WasmJS.
 */
public interface BackgroundSyncScheduler {
  /**
   * Registers or updates periodic background synchronization according to [policy].
   *
   * @param policy Scheduling interval and platform execution constraints.
   */
  public fun schedulePeriodicSync(policy: SyncSchedulePolicy = SyncSchedulePolicy())

  /**
   * Enqueues or executes a one-shot synchronization pass for [trigger].
   *
   * @param trigger Origin of the immediate sync request.
   */
  public fun triggerImmediateSync(trigger: SyncTrigger)

  /**
   * Cancels all scheduled and pending background synchronization work (for example on sign-out or opt-out).
   */
  public fun cancelAll()
}
