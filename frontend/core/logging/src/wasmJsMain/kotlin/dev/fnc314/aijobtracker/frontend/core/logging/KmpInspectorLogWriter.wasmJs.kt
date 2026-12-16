package dev.fnc314.aijobtracker.frontend.core.logging

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Severity

/**
 * Creates the WasmJS [LogWriter] that forwards Kermit log entries to the browser `console.*` API.
 *
 * @return A WasmJS [LogWriter] delegating to `console.log`, `console.info`, `console.warn`,
 * and `console.error`.
 */
public actual fun kmpInspectorLogWriter(): LogWriter = WasmJsConsoleLogWriter()

@JsName("console")
private external object BrowserConsole {
  /** Writes a debug or verbose log message to the browser console. */
  public fun log(message: String)

  /** Writes an informational log message to the browser console. */
  public fun info(message: String)

  /** Writes a warning log message to the browser console. */
  public fun warn(message: String)

  /** Writes an error log message to the browser console. */
  public fun error(message: String)
}

private class WasmJsConsoleLogWriter : LogWriter() {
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
      Severity.Verbose, Severity.Debug -> BrowserConsole.log(output)
      Severity.Info -> BrowserConsole.info(output)
      Severity.Warn -> BrowserConsole.warn(output)
      Severity.Error, Severity.Assert -> BrowserConsole.error(output)
    }
  }
}
