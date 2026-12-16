package dev.fnc314.aijobtracker.frontend.app.core.sync

import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncCoordinator
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncScheduler
import dev.fnc314.aijobtracker.frontend.core.data.sync.SyncSchedulePolicy
import dev.fnc314.aijobtracker.frontend.core.data.sync.SyncTrigger
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Desktop JVM [BackgroundSyncScheduler] running a supervised periodic coroutine loop while the
 * desktop application process is active.
 *
 * @property coordinator Shared [BackgroundSyncCoordinator] invoked on each scheduled or focus-driven tick.
 */
public class DesktopBackgroundSyncScheduler(private val coordinator: BackgroundSyncCoordinator) :
  BackgroundSyncScheduler {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var periodicJob: Job? = null
  private var immediateJob: Job? = null

  override fun schedulePeriodicSync(policy: SyncSchedulePolicy) {
    periodicJob?.cancel()
    periodicJob = scope.launch {
      AppLogger.d(TAG) { "Scheduled Desktop periodic sync every ${policy.interval}" }
      while (isActive) {
        delay(policy.interval)
        coordinator.sync(trigger = SyncTrigger.PERIODIC)
      }
    }
  }

  override fun triggerImmediateSync(trigger: SyncTrigger) {
    immediateJob?.cancel()
    immediateJob = scope.launch {
      coordinator.sync(trigger = trigger)
    }
  }

  override fun cancelAll() {
    periodicJob?.cancel()
    periodicJob = null
    immediateJob?.cancel()
    immediateJob = null
    AppLogger.d(TAG) { "Cancelled Desktop background sync jobs" }
  }

  private companion object {
    private const val TAG = "DesktopSyncScheduler"
  }
}
