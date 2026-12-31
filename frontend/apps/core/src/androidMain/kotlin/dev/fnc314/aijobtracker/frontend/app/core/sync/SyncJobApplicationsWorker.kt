package dev.fnc314.aijobtracker.frontend.app.core.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncCoordinator
import dev.fnc314.aijobtracker.frontend.core.data.sync.SyncTrigger
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger

/**
 * Android `WorkManager` [CoroutineWorker] executing background cache synchronization via
 * [BackgroundSyncCoordinator].
 *
 * Constructed by Koin (`koin-androidx-workmanager` + `worker<SyncJobApplicationsWorker>()`).
 *
 * @param appContext Application [Context] provided by WorkManager.
 * @param params [WorkerParameters] supplying input data and retry attempt metadata.
 * @param coordinator Shared [BackgroundSyncCoordinator] executing authenticated sync tasks.
 */
public class SyncJobApplicationsWorker(
  appContext: Context,
  params: WorkerParameters,
  private val coordinator: BackgroundSyncCoordinator,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val triggerName = inputData.getString(KEY_TRIGGER)
    val trigger = SyncTrigger.entries.firstOrNull { it.name == triggerName } ?: SyncTrigger.PERIODIC
    AppLogger.d(TAG) { "WorkManager executing background sync trigger=$trigger attempt=$runAttemptCount" }

    return when (val result = coordinator.sync(trigger = trigger)) {
      is OperationResult.Success -> {
        Result.success()
      }

      is OperationResult.Failure -> {
        AppLogger.w(TAG) { "WorkManager sync failed (attempt=$runAttemptCount): ${result.message}" }
        if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
          Result.retry()
        } else {
          Result.failure()
        }
      }
    }
  }

  /** Input data keys and retry bounds for [SyncJobApplicationsWorker]. */
  public companion object {
    private const val TAG = "SyncJobAppsWorker"
    private const val MAX_RETRY_ATTEMPTS = 3

    /** Input data key specifying the originating [SyncTrigger.name]. */
    public const val KEY_TRIGGER: String = "sync_trigger"
  }
}
