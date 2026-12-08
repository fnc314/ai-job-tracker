package dev.fnc314.aijobtracker.frontend.core.logging

import co.touchlab.kermit.LogWriter

/**
 * Creates a platform-specific Kermit [LogWriter] that forwards log entries to KMP Inspector's
 * Logs panel on mobile targets (Android, iOS), standard output on Desktop JVM, and `console.*`
 * on web targets (JS, WasmJS).
 *
 * @return A platform [LogWriter] instance.
 */
public expect fun kmpInspectorLogWriter(): LogWriter
