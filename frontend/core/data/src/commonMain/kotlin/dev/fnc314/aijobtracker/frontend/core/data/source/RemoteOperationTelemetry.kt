package dev.fnc314.aijobtracker.frontend.core.data.source

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Firestore operation metadata used to create HTTP-shaped Inspector network records. */
internal enum class RemoteOperationKind(
  /** HTTP method displayed for this Firestore operation. */
  internal val httpMethod: String,
) {
  /** Reads a collection once. */
  GET_COLLECTION("GET"),

  /** Reads a single document. */
  GET_DOCUMENT("GET"),

  /** Subscribes to collection snapshot updates. */
  OBSERVE_COLLECTION("GET"),

  /** Creates or replaces a document. */
  SET_DOCUMENT("PUT"),

  /** Updates selected fields in a document. */
  UPDATE_DOCUMENT("PATCH"),
}

/** A platform-neutral record describing one Firestore read, write, or snapshot event. */
internal data class RemoteOperationRecord(
  /** Firestore operation represented by this record. */
  internal val operation: RemoteOperationKind,
  /** Firebase project identifier. */
  internal val projectId: String,
  /** Collection or document path. */
  internal val path: String,
  /** Source that produced the data, such as `SERVER` or `CACHE_FALLBACK`. */
  internal val source: String,
  /** Elapsed operation time in milliseconds. */
  internal val durationMillis: Long,
  /** HTTP-style status code, or `null` for a transport-level unavailable status. */
  internal val statusCode: Int?,
  /** Human-readable status reason. */
  internal val reasonPhrase: String,
  /** Optional serialized write payload. */
  internal val requestPayloadJson: String? = null,
  /** Optional serialized response summary. */
  internal val responseSummaryJson: String? = null,
  /** Optional error details for failed operations. */
  internal val errorText: String? = null,
)

/** Formats bounded Firestore telemetry in a platform-independent way. */
internal object RemoteOperationFormatter {
  /** Project identifier used when Firebase is not configured with one. */
  internal const val DEFAULT_PROJECT_ID: String = "dev-fnc314-ai-job-tracker"

  /** Maximum number of characters retained in request and response JSON bodies. */
  internal const val MAX_BODY_CHARS: Int = 4096

  private const val TRUNCATION_SUFFIX: String = "..."
  private const val STATUS_PERMISSION_DENIED: Int = 403
  private const val STATUS_UNAUTHENTICATED: Int = 401
  private const val STATUS_NOT_FOUND: Int = 404
  private const val STATUS_INTERNAL_ERROR: Int = 500
  private const val STATUS_UNAVAILABLE: String = "Unavailable"
  private const val STATUS_PERMISSION_DENIED_REASON: String = "Permission Denied"
  private const val STATUS_UNAUTHENTICATED_REASON: String = "Unauthenticated"
  private const val STATUS_NOT_FOUND_REASON: String = "Not Found"
  private const val STATUS_INTERNAL_ERROR_REASON: String = "Firestore Error"
  private val HIGH_SURROGATES: CharRange = '\uD800'..'\uDBFF'

  /**
   * Builds the Inspector URL for a Firestore path, using the default project when blank.
   *
   * @param projectId Firebase project identifier, or a blank value to use the default.
   * @param path Collection or document path.
   * @return A `firestore://` URL with leading slashes removed from [path].
   */
  internal fun buildUrl(projectId: String, path: String): String =
    "firestore://${projectId.ifBlank { DEFAULT_PROJECT_ID }}/${path.trimStart('/')}"

  /**
   * Maps common Firestore status tokens and transport failures to HTTP-style telemetry status.
   *
   * @param throwable Exception raised by the Firestore operation.
   * @return The mapped status code, if available, and a concise reason phrase.
   */
  internal fun mapErrorStatus(throwable: Throwable): Pair<Int?, String> {
    val errorDescription = "${throwable.message.orEmpty()} ${throwable::class.simpleName.orEmpty()}"
      .uppercase()

    return when {
      errorDescription.contains("PERMISSION_DENIED") -> {
        STATUS_PERMISSION_DENIED to STATUS_PERMISSION_DENIED_REASON
      }

      errorDescription.contains("UNAUTHENTICATED") -> {
        STATUS_UNAUTHENTICATED to STATUS_UNAUTHENTICATED_REASON
      }

      errorDescription.contains("NOT_FOUND") -> {
        STATUS_NOT_FOUND to STATUS_NOT_FOUND_REASON
      }

      errorDescription.contains("UNAVAILABLE") ||
        errorDescription.contains("OFFLINE") ||
        errorDescription.contains("NETWORK") ||
        errorDescription.contains("DEADLINE_EXCEEDED") -> {
        null to STATUS_UNAVAILABLE
      }

      else -> {
        STATUS_INTERNAL_ERROR to STATUS_INTERNAL_ERROR_REASON
      }
    }
  }

  /**
   * Encodes a collection count and source as compact JSON.
   *
   * @param collectionPath Path of the Firestore collection.
   * @param count Number of documents in the collection.
   * @param source Source that produced the collection result.
   * @return A bounded JSON summary object.
   */
  internal fun formatCollectionSummary(
    collectionPath: String,
    count: Int,
    source: String,
  ): String = encodeBounded(
    buildJsonObject {
      put("collection", collectionPath)
      put("count", count)
      put("source", source)
    },
  )

  /**
   * Encodes single-document metadata and fields as bounded JSON.
   *
   * @param path Document path.
   * @param exists Whether the document exists.
   * @param fields Document fields, or an empty map when it does not exist.
   * @param source Source that produced the document result.
   * @return A JSON summary object truncated to [MAX_BODY_CHARS] characters.
   */
  internal fun formatDocumentSummary(
    path: String,
    exists: Boolean,
    fields: Map<String, Any?>,
    source: String,
  ): String = encodeBounded(
    buildJsonObject {
      put("path", path)
      put("exists", exists)
      put("fields", fields.toJsonElement())
      put("source", source)
    },
  )

  /**
   * Encodes document fields recursively as a bounded JSON object.
   *
   * @param fields Fields to encode.
   * @return A JSON object truncated to [MAX_BODY_CHARS] characters.
   */
  internal fun formatFieldsPayload(fields: Map<String, Any?>): String = encodeBounded(fields.toJsonElement())

  /**
   * Truncates text to [maxChars], appending an ellipsis when space permits.
   *
   * The returned prefix never ends with half of a UTF-16 surrogate pair.
   *
   * @param text Text to truncate.
   * @param maxChars Maximum output length.
   * @return Original text when it fits, otherwise a bounded prefix with an ellipsis.
   */
  internal fun truncate(text: String, maxChars: Int = MAX_BODY_CHARS): String {
    if (maxChars <= 0) {
      return ""
    }
    if (text.length <= maxChars) {
      return text
    }
    if (maxChars <= TRUNCATION_SUFFIX.length) {
      return text.take(maxChars)
    }

    val prefixLength = maxChars - TRUNCATION_SUFFIX.length
    val safePrefixLength = if (text[prefixLength - 1] in HIGH_SURROGATES) {
      prefixLength - 1
    } else {
      prefixLength
    }
    return text.take(safePrefixLength) + TRUNCATION_SUFFIX
  }

  private fun encodeBounded(element: JsonElement): String =
    truncate(Json.encodeToString(JsonElement.serializer(), element))

  private fun Map<String, Any?>.toJsonElement(): JsonObject = buildJsonObject {
    forEach { (key, value) -> put(key, value.toJsonElement()) }
  }

  private fun Any?.toJsonElement(): JsonElement = when (this) {
    null -> {
      JsonNull
    }

    is JsonElement -> {
      this
    }

    is String -> {
      JsonPrimitive(this)
    }

    is Boolean -> {
      JsonPrimitive(this)
    }

    is Number -> {
      if (toDouble().isFinite()) {
        JsonPrimitive(this)
      } else {
        JsonPrimitive(toString())
      }
    }

    is Map<*, *> -> {
      buildJsonObject {
        forEach { (key, value) -> put(key?.toString().orEmpty(), value.toJsonElement()) }
      }
    }

    is Iterable<*> -> {
      buildJsonArray { forEach { add(it.toJsonElement()) } }
    }

    is Array<*> -> {
      buildJsonArray { forEach { add(it.toJsonElement()) } }
    }

    else -> {
      JsonPrimitive(toString())
    }
  }
}

/**
 * Creates a concise, single-line log message for a Firestore telemetry record.
 *
 * @param record Operation details to include in the log.
 * @return A formatted message without serialized request or response bodies.
 */
internal fun formatRemoteOperationLogMessage(record: RemoteOperationRecord): String {
  val status = record.statusCode?.toString() ?: "n/a"
  val error = record.errorText?.let {
    val safeError = RemoteOperationFormatter.truncate(it)
      .replace('\r', ' ')
      .replace('\n', ' ')
    " error=$safeError"
  }.orEmpty()

  return "${record.operation.httpMethod} " +
    "${RemoteOperationFormatter.buildUrl(record.projectId, record.path)} " +
    "source=${record.source} status=$status reason=${record.reasonPhrase} " +
    "duration=${record.durationMillis}ms$error"
}

/**
 * Records a Firestore operation using the platform's Inspector and logging integrations.
 *
 * Android and iOS publish structured requests to KMP Inspector; other targets provide tagged
 * application logging without a KMP Inspector dependency.
 *
 * @param record Platform-neutral details for the completed or failed operation.
 */
internal expect fun recordRemoteOperationTelemetry(record: RemoteOperationRecord)
