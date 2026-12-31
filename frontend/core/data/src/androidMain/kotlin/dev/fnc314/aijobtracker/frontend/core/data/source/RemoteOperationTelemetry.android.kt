package dev.fnc314.aijobtracker.frontend.core.data.source

import com.waqas028.kmpinspector.Inspector
import com.waqas028.kmpinspector.domain.model.HttpHeader
import com.waqas028.kmpinspector.domain.model.NetworkRequest
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.time.Clock

// High-bit positive namespace disjoint from InspectorStore.nextId (1..N) and KmpInspectorPlugin (epoch millis).
private const val INITIAL_TELEMETRY_ID: Long = 1L shl 60
private const val TELEMETRY_ID_INCREMENT: Long = 1L
private const val EMPTY_BODY_BYTES: Long = 0L
private const val FIRESTORE_PROTOCOL: String = "firestore-grpc"
private const val JSON_CONTENT_TYPE: String = "application/json"
private const val TELEMETRY_LOG_TAG: String = "RemoteDataSource"

@OptIn(ExperimentalAtomicApi::class)
private val telemetryIds: AtomicLong = AtomicLong(INITIAL_TELEMETRY_ID)

@OptIn(ExperimentalAtomicApi::class)
private fun nextTelemetryId(): Long {
  while (true) {
    val currentId = telemetryIds.load()
    val nextId = currentId + TELEMETRY_ID_INCREMENT
    if (telemetryIds.compareAndSet(currentId, nextId)) {
      return nextId
    }
  }
}

/**
 * Records Firestore telemetry on Android, logging every operation and publishing to Inspector
 * when it is enabled.
 *
 * @param record Platform-neutral details for the completed or failed operation.
 */
@OptIn(ExperimentalAtomicApi::class)
internal actual fun recordRemoteOperationTelemetry(record: RemoteOperationRecord) {
  val message = formatRemoteOperationLogMessage(record)
  if (record.errorText != null) {
    AppLogger.e(TELEMETRY_LOG_TAG) { message }
  } else {
    AppLogger.d(TELEMETRY_LOG_TAG) { message }
  }

  if (Inspector.enabled) {
    val request = NetworkRequest(
      id = nextTelemetryId(),
      method = record.operation.httpMethod,
      url = RemoteOperationFormatter.buildUrl(record.projectId, record.path),
      statusCode = record.statusCode,
      reasonPhrase = record.reasonPhrase,
      durationMillis = record.durationMillis,
      requestBytes = record.requestPayloadJson?.encodeToByteArray()?.size?.toLong() ?: EMPTY_BODY_BYTES,
      responseBytes = record.responseSummaryJson?.encodeToByteArray()?.size?.toLong() ?: EMPTY_BODY_BYTES,
      protocol = FIRESTORE_PROTOCOL,
      timestampMillis = Clock.System.now().toEpochMilliseconds(),
      requestHeaders = listOf(
        HttpHeader("X-Firestore-Operation", record.operation.name),
        HttpHeader("X-Firestore-Source", record.source),
      ),
      responseHeaders = listOf(HttpHeader("Content-Type", JSON_CONTENT_TYPE)),
      requestBody = record.requestPayloadJson,
      responseBody = record.responseSummaryJson,
      contentType = JSON_CONTENT_TYPE,
      errorText = record.errorText,
    )
    Inspector.recordRequest(request)
  }
}
