package dev.fnc314.aijobtracker.frontend.core.logging

import android.os.Handler
import android.os.Looper
import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Severity
import com.waqas028.kmpinspector.InspectorLog

/**
 * Creates the Android [LogWriter] that forwards Kermit log entries to KMP Inspector.
 *
 * Posts writes to the main [Looper] so `InspectorLog` never mutates `InspectorStore.logs`
 * (a Compose `SnapshotStateList`) synchronously inside an active composition snapshot, avoiding
 * concurrent snapshot conflicts with `LogcatCollector` and background threads.
 *
 * @return An Android [LogWriter] backed by KMP Inspector.
 */
public actual fun kmpInspectorLogWriter(): LogWriter = AndroidKmpInspectorLogWriter()

private class AndroidKmpInspectorLogWriter : LogWriter() {
  private val mainHandler: Handler? by lazy {
    Looper.getMainLooper()?.let(::Handler)
  }

  override fun log(
    severity: Severity,
    message: String,
    tag: String,
    throwable: Throwable?,
  ) {
    val handler = mainHandler ?: return
    handler.post {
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
