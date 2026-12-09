package dev.fnc314.aijobtracker.frontend.app.core.sync

import dev.fnc314.aijobtracker.frontend.app.core.initIosApp
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncCoordinator
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncScheduler
import dev.fnc314.aijobtracker.frontend.core.data.sync.SyncSchedulePolicy
import dev.fnc314.aijobtracker.frontend.core.data.sync.SyncTrigger
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import platform.BackgroundTasks.BGAppRefreshTaskRequest
import platform.BackgroundTasks.BGTaskScheduler
import platform.Foundation.NSDate
import platform.Foundation.dateWithTimeIntervalSinceNow

/**
 * iOS [BackgroundSyncScheduler] backed by `BGTaskScheduler` (`BGAppRefreshTaskRequest`).
 *
 * Schedules system-managed background app refresh windows and provides an immediate foreground /
 * silent-push execution path via [BackgroundSyncCoordinator].
 *
 * @property coordinator Shared [BackgroundSyncCoordinator] invoked on foreground or background wakeups.
 */
@OptIn(ExperimentalForeignApi::class)
public class IosBackgroundSyncScheduler(private val coordinator: BackgroundSyncCoordinator) :
  BackgroundSyncScheduler {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private var activeJob: Job? = null

  override fun schedulePeriodicSync(policy: SyncSchedulePolicy) {
    val intervalSeconds = policy.interval.inWholeSeconds.coerceAtLeast(MIN_IOS_REFRESH_SECONDS).toDouble()
    val request = BGAppRefreshTaskRequest(identifier = REFRESH_TASK_IDENTIFIER).apply {
      earliestBeginDate = NSDate.dateWithTimeIntervalSinceNow(intervalSeconds)
    }
    runCatching {
      BGTaskScheduler.sharedScheduler.submitTaskRequest(request, null)
    }.onSuccess {
      AppLogger.d(TAG) { "Submitted iOS BGAppRefreshTaskRequest earliestBegin=${intervalSeconds}s" }
    }.onFailure { error ->
      AppLogger.w(TAG) { "Could not submit iOS BGAppRefreshTaskRequest: ${error.message}" }
    }
  }

  override fun triggerImmediateSync(trigger: SyncTrigger) {
    activeJob?.cancel()
    activeJob = scope.launch {
      coordinator.sync(trigger = trigger)
    }
  }

  override fun cancelAll() {
    activeJob?.cancel()
    activeJob = null
    BGTaskScheduler.sharedScheduler.cancelTaskRequestWithIdentifier(REFRESH_TASK_IDENTIFIER)
    AppLogger.d(TAG) { "Cancelled iOS BGTaskScheduler sync requests" }
  }

  /**
   * Executes a single iOS background refresh or silent-push synchronization pass and notifies [onComplete].
   *
   * Returns a cancellable handle lambda so Swift's `BGTask.expirationHandler` can abort in-flight work.
   *
   * @param trigger Originating [SyncTrigger] (`PERIODIC` for `BGAppRefreshTask`, `PUSH_NOTIFICATION` for APNs).
   * @param onComplete Callback invoked with `true` on success and `false` on failure.
   * @return Cancellation lambda to invoke if iOS signals task expiration.
   */
  public fun runBackgroundTask(
    trigger: SyncTrigger = SyncTrigger.PERIODIC,
    onComplete: (Boolean) -> Unit,
  ): () -> Unit {
    val job = scope.launch {
      val succeeded = coordinator.sync(trigger = trigger) is OperationResult.Success
      onComplete(succeeded)
    }
    return { job.cancel() }
  }

  /** Constants for iOS `BGTaskScheduler` registration matching `Info.plist`. */
  public companion object {
    private const val TAG = "IosSyncScheduler"
    private const val MIN_IOS_REFRESH_SECONDS = 900L

    /** `BGTaskSchedulerPermittedIdentifiers` entry configured in `Info.plist`. */
    public const val REFRESH_TASK_IDENTIFIER: String = "dev.fnc314.aijobtracker.refresh"
  }
}

/**
 * Swift-friendly entry point invoked by `iOSApp.swift` inside `BGTaskScheduler.shared.register(...)`
 * and future APNs silent-push delegates.
 *
 * Ensures the shared Koin graph is initialized, runs [BackgroundSyncCoordinator] via
 * [IosBackgroundSyncScheduler], and returns a cancellation callback for `task.expirationHandler`.
 *
 * @param onComplete Completion callback invoked with `true` if sync succeeded or cleanly skipped.
 * @return Cancellation lambda for iOS background task expiration handling.
 */
public fun performIosBackgroundRefresh(onComplete: (Boolean) -> Unit): () -> Unit {
  val koin = initIosApp()
  val scheduler = koin.get<IosBackgroundSyncScheduler>()
  return scheduler.runBackgroundTask(trigger = SyncTrigger.PERIODIC, onComplete = onComplete)
}

/**
 * Swift-friendly helper notifying the shared scheduler when the iOS scene transitions to `.background`
 * or `.active`.
 *
 * @param isActive `true` when entering foreground (`APP_FOREGROUND` revalidation), `false` when entering background.
 */
public fun onIosScenePhaseChanged(isActive: Boolean) {
  val koin = initIosApp()
  val scheduler = koin.get<BackgroundSyncScheduler>()
  if (isActive) {
    scheduler.triggerImmediateSync(SyncTrigger.APP_FOREGROUND)
  } else {
    scheduler.schedulePeriodicSync()
  }
}
