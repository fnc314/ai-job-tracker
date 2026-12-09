package dev.fnc314.aijobtracker.frontend.core.data.source

import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger

private const val TELEMETRY_LOG_TAG: String = "RemoteDataSource"

/**
 * Logs Firestore telemetry on WebAssembly JavaScript without loading the KMP Inspector runtime.
 *
 * @param record Platform-neutral details for the completed or failed operation.
 */
internal actual fun recordRemoteOperationTelemetry(record: RemoteOperationRecord) {
  val message = formatRemoteOperationLogMessage(record)
  if (record.errorText != null) {
    AppLogger.e(TELEMETRY_LOG_TAG) { message }
  } else {
    AppLogger.d(TELEMETRY_LOG_TAG) { message }
  }
}
