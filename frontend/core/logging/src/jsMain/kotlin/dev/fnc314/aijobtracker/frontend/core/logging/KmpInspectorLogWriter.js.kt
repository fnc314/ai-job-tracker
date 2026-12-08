package dev.fnc314.aijobtracker.frontend.core.logging

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Severity

/**
 * Creates the JS [LogWriter] that forwards Kermit log entries to the browser `console.*` API.
 *
 * @return A JS [LogWriter] delegating to `console.log`, `console.info`, `console.warn`,
 * and `console.error`.
 */
public actual fun kmpInspectorLogWriter(): LogWriter = JsConsoleLogWriter()

private class JsConsoleLogWriter : LogWriter() {
  override fun log(
    severity: Severity,
    message: String,
    tag: String,
    throwable: Throwable?,
  ) {
    val output = buildString {
      if (tag.isNotBlank()) {
        append('(')
        append(tag)
        append(") ")
      }
      append(message)
      throwable?.let {
        append('\n')
        append(it.stackTraceToString())
      }
    }
    when (severity) {
      Severity.Verbose, Severity.Debug -> console.log(output)
      Severity.Info -> console.info(output)
      Severity.Warn -> console.warn(output)
      Severity.Error, Severity.Assert -> console.error(output)
    }
  }
}
