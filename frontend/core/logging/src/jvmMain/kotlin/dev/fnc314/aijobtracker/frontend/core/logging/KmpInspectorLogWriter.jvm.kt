package dev.fnc314.aijobtracker.frontend.core.logging

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Severity

/**
 * Creates the Desktop JVM [LogWriter] that writes formatted log entries to standard output.
 *
 * Avoids the KMP Inspector desktop artifact's Java 25 runtime requirement while preserving
 * structured log visibility on the Java 21 desktop runtime.
 *
 * @return A Desktop JVM [LogWriter] writing to `System.out`.
 */
public actual fun kmpInspectorLogWriter(): LogWriter = JvmStdoutLogWriter()

private class JvmStdoutLogWriter : LogWriter() {
  override fun log(
    severity: Severity,
    message: String,
    tag: String,
    throwable: Throwable?,
  ) {
    val prefix =
      if (tag.isNotBlank()) {
        "[$severity] ($tag) "
      } else {
        "[$severity] "
      }
    println("$prefix$message")
    throwable?.let { println(it.stackTraceToString()) }
  }
}
