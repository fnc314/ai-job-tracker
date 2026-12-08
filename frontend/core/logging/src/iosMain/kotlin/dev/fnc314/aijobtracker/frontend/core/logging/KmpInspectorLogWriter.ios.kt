package dev.fnc314.aijobtracker.frontend.core.logging

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Severity
import com.waqas028.kmpinspector.InspectorLog
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * Creates the iOS [LogWriter] that forwards Kermit log entries to KMP Inspector.
 *
 * Dispatches writes asynchronously onto the main GCD queue so `InspectorLog` never mutates
 * `InspectorStore.logs` (a Compose `SnapshotStateList`) synchronously inside an active composition
 * snapshot, avoiding concurrent snapshot conflicts with background threads.
 *
 * @return An iOS [LogWriter] backed by KMP Inspector.
 */
public actual fun kmpInspectorLogWriter(): LogWriter = IosKmpInspectorLogWriter()

private class IosKmpInspectorLogWriter : LogWriter() {
  override fun log(
    severity: Severity,
    message: String,
    tag: String,
    throwable: Throwable?,
  ) {
    dispatch_async(dispatch_get_main_queue()) {
      when (severity) {
        Severity.Verbose -> InspectorLog.v(tag, message)
        Severity.Debug -> InspectorLog.d(tag, message)
        Severity.Info -> InspectorLog.i(tag, message)
        Severity.Warn -> InspectorLog.w(tag, message)
        Severity.Error -> InspectorLog.e(tag, message)
        Severity.Assert -> InspectorLog.e(tag, message)
      }
      throwable?.let { InspectorLog.e(tag, it.stackTraceToString()) }
    }
  }
}
