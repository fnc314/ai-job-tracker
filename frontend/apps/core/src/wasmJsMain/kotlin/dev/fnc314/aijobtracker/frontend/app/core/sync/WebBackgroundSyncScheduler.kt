package dev.fnc314.aijobtracker.frontend.app.core.sync

import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncCoordinator
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncScheduler
import dev.fnc314.aijobtracker.frontend.core.data.sync.SyncSchedulePolicy
import dev.fnc314.aijobtracker.frontend.core.data.sync.SyncTrigger
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.w3c.dom.events.Event
import kotlin.js.ExperimentalWasmJsInterop

@OptIn(ExperimentalWasmJsInterop::class)
private fun isDocumentVisible(): Boolean = js("document.visibilityState === 'visible'")

/**
 * Web WasmJS [BackgroundSyncScheduler] driven by browser Page Visibility (`visibilitychange`),
 * connectivity restoration (`online`), and a visibility-gated periodic `setInterval`.
 *
 * @property coordinator Shared [BackgroundSyncCoordinator] invoked when the tab is active or reconnected.
 */
public class WebBackgroundSyncScheduler(private val coordinator: BackgroundSyncCoordinator) :
  BackgroundSyncScheduler {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private var intervalId: Int? = null
  private var activeJob: Job? = null
  private var listenersAttached: Boolean = false

  private val visibilityListener: (Event) -> Unit = {
    if (isDocumentVisible()) {
      triggerImmediateSync(SyncTrigger.APP_FOREGROUND)
    }
  }

  private val onlineListener: (Event) -> Unit = {
    triggerImmediateSync(SyncTrigger.APP_FOREGROUND)
  }

  @OptIn(ExperimentalWasmJsInterop::class)
  override fun schedulePeriodicSync(policy: SyncSchedulePolicy) {
    cancelAll()
    attachListeners()
    val intervalMs = policy.interval.inWholeMilliseconds.coerceAtLeast(MIN_WEB_INTERVAL_MS).toInt()
    intervalId = window.setInterval(
      handler = {
        if (isDocumentVisible()) {
          triggerImmediateSync(SyncTrigger.PERIODIC)
        }
        null
      },
      timeout = intervalMs,
    )
    AppLogger.d(TAG) { "Scheduled Web WasmJS background sync every ${policy.interval}" }
  }

  override fun triggerImmediateSync(trigger: SyncTrigger) {
    activeJob?.cancel()
    activeJob = scope.launch {
      coordinator.sync(trigger = trigger)
    }
  }

  override fun cancelAll() {
    intervalId?.let { window.clearInterval(it) }
    intervalId = null
    activeJob?.cancel()
    activeJob = null
    detachListeners()
    AppLogger.d(TAG) { "Cancelled Web WasmJS background sync listeners and timers" }
  }

  private fun attachListeners() {
    if (listenersAttached) {
      return
    }
    document.addEventListener("visibilitychange", visibilityListener)
    window.addEventListener("online", onlineListener)
    listenersAttached = true
  }

  private fun detachListeners() {
    if (!listenersAttached) {
      return
    }
    document.removeEventListener("visibilitychange", visibilityListener)
    window.removeEventListener("online", onlineListener)
    listenersAttached = false
  }

  private companion object {
    private const val TAG = "WebWasmSyncScheduler"
    private const val MIN_WEB_INTERVAL_MS = 60_000L
  }
}
