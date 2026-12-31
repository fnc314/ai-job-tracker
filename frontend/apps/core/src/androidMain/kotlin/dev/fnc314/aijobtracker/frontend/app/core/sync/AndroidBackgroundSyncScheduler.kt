package dev.fnc314.aijobtracker.frontend.app.core.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncScheduler
import dev.fnc314.aijobtracker.frontend.core.data.sync.SyncSchedulePolicy
import dev.fnc314.aijobtracker.frontend.core.data.sync.SyncTrigger
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import java.util.concurrent.TimeUnit

/**
 * Android [BackgroundSyncScheduler] backed by Jetpack `WorkManager`.
 *
 * Schedules battery-aware, network-constrained periodic background syncs and expedited one-shot
 * syncs for incoming push notifications.
 *
 * @param context Android application [Context] used to resolve [WorkManager].
 */
public class AndroidBackgroundSyncScheduler(private val context: Context) : BackgroundSyncScheduler {

  override fun schedulePeriodicSync(policy: SyncSchedulePolicy) {
    val repeatMinutes = policy.interval.inWholeMinutes
      .coerceAtLeast(MIN_PERIODIC_INTERVAL_MINUTES)
    val constraints = Constraints.Builder()
      .setRequiredNetworkType(
        if (policy.requireUnmeteredNetwork) {
          NetworkType.UNMETERED
        } else {
          NetworkType.CONNECTED
        },
      )
      .setRequiresBatteryNotLow(policy.requireBatteryNotLow)
      .build()

    val request = PeriodicWorkRequestBuilder<SyncJobApplicationsWorker>(
      repeatInterval = repeatMinutes,
      repeatIntervalTimeUnit = TimeUnit.MINUTES,
    )
      .setConstraints(constraints)
      .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_DELAY_MINUTES, TimeUnit.MINUTES)
      .setInputData(workDataOf(SyncJobApplicationsWorker.KEY_TRIGGER to SyncTrigger.PERIODIC.name))
      .build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
      UNIQUE_PERIODIC_WORK,
      ExistingPeriodicWorkPolicy.UPDATE,
      request,
    )
    AppLogger.d(TAG) { "Scheduled Android WorkManager periodic sync every ${repeatMinutes}m" }
  }

  override fun triggerImmediateSync(trigger: SyncTrigger) {
    val constraints = Constraints.Builder()
      .setRequiredNetworkType(NetworkType.CONNECTED)
      .build()

    val request = OneTimeWorkRequestBuilder<SyncJobApplicationsWorker>()
      .setConstraints(constraints)
      .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
      .setInputData(workDataOf(SyncJobApplicationsWorker.KEY_TRIGGER to trigger.name))
      .build()

    WorkManager.getInstance(context).enqueueUniqueWork(
      UNIQUE_IMMEDIATE_WORK,
      ExistingWorkPolicy.REPLACE,
      request,
    )
    AppLogger.d(TAG) { "Enqueued immediate Android WorkManager sync trigger=$trigger" }
  }

  override fun cancelAll() {
    val workManager = WorkManager.getInstance(context)
    workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
    workManager.cancelUniqueWork(UNIQUE_IMMEDIATE_WORK)
    AppLogger.d(TAG) { "Cancelled all Android WorkManager background sync jobs" }
  }

  /** Unique WorkManager job identifiers and scheduling constants. */
  public companion object {
    private const val TAG = "AndroidSyncScheduler"
    private const val BACKOFF_DELAY_MINUTES = 5L
    private const val MIN_PERIODIC_INTERVAL_MINUTES = PeriodicWorkRequest.MIN_PERIODIC_INTERVAL_MILLIS / 60_000L

    /** Unique name for the periodic background sync WorkManager request. */
    public const val UNIQUE_PERIODIC_WORK: String = "job_tracker_periodic_sync"

    /** Unique name for one-shot push/foreground WorkManager sync requests. */
    public const val UNIQUE_IMMEDIATE_WORK: String = "job_tracker_immediate_sync"
  }
}
