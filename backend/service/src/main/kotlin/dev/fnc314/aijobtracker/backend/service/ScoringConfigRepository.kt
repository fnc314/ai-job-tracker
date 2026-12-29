package dev.fnc314.aijobtracker.backend.service

import com.google.cloud.firestore.SetOptions
import dev.fnc314.aijobtracker.backend.BackendService
import dev.fnc314.aijobtracker.backend.ranking.ScoringWeights
import dev.fnc314.aijobtracker.records.parser.SchemaVersion
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.time.Instant

/**
 * HTTP response payload returned by `/settings/scoring-weights`.
 *
 * @property weights Active [ScoringWeights] configuration.
 * @property schemaVersion Canonical tracker schema version ([SchemaVersion.CURRENT]).
 * @property updatedAt ISO-8601 timestamp when configuration was last persisted.
 * @property source Resolution source indicator (`FIRESTORE` or `DEFAULT`).
 */
@Serializable
public data class ScoringWeightsResponse(
  public val weights: ScoringWeights,
  public val schemaVersion: Int = SchemaVersion.CURRENT,
  public val updatedAt: String = "",
  public val source: String = "DEFAULT",
)

/**
 * Storage abstraction backing [ScoringConfigRepository] for Firestore and in-memory route tests.
 */
public interface ScoringConfigStore {
  /**
   * Reads raw `meta/scoring-weights` document fields, or returns `null` if absent.
   */
  public fun readDocument(): Map<String, Any?>?

  /**
   * Persists raw `meta/scoring-weights` document fields.
   *
   * @param fields Nested map conforming to Firestore document types.
   */
  public fun writeDocument(fields: Map<String, Any?>): Unit

  /**
   * Deletes the `meta/scoring-weights` override document from Firestore.
   */
  public fun deleteDocument(): Unit
}

/**
 * Default Firestore implementation of [ScoringConfigStore] targeting `meta/scoring-weights`.
 */
public object FirestoreScoringConfigStore : ScoringConfigStore {
  private const val COLLECTION = "meta"
  private const val DOCUMENT_ID = "scoring-weights"

  override fun readDocument(): Map<String, Any?>? = BackendService.remoteDatabase
    .collection(COLLECTION)
    .document(DOCUMENT_ID)
    .get()
    .get()
    .takeIf { it.exists() }
    ?.data

  override fun writeDocument(fields: Map<String, Any?>) {
    BackendService.remoteDatabase
      .collection(COLLECTION)
      .document(DOCUMENT_ID)
      .set(fields, SetOptions.merge())
      .get()
  }

  override fun deleteDocument() {
    BackendService.remoteDatabase
      .collection(COLLECTION)
      .document(DOCUMENT_ID)
      .delete()
      .get()
  }
}

/**
 * Repository managing persistent [ScoringWeights] configuration in Firestore `meta/scoring-weights`,
 * falling back to Firebase Remote Config defaults and then [ScoringWeights.DEFAULT].
 *
 * @property store Backing [ScoringConfigStore] implementation.
 * @property remoteConfigService Backing [RemoteConfigService] for Remote Config defaults.
 */
public class ScoringConfigRepository(
  private val store: ScoringConfigStore = FirestoreScoringConfigStore,
  private val remoteConfigService: RemoteConfigService = RemoteConfigService(),
) {
  private val jsonCodec =
    Json {
      ignoreUnknownKeys = true
      encodeDefaults = true
    }

  /**
   * Loads active scoring weights from Firestore `meta/scoring-weights`, falling back cleanly
   * to [ScoringWeights.DEFAULT] when the document is absent or Firestore is unreachable.
   *
   * @return Current [ScoringWeightsResponse].
   */
  public fun getScoringConfig(): ScoringWeightsResponse {
    val raw = runCatching { store.readDocument() }.getOrNull()
    if (raw == null) {
      val remoteDefault = remoteConfigService.getDefaultScoringWeightsOrNull()
      return if (remoteDefault != null) {
        ScoringWeightsResponse(
          weights = remoteDefault,
          schemaVersion = SchemaVersion.CURRENT,
          updatedAt = "",
          source = "REMOTE_CONFIG",
        )
      } else {
        ScoringWeightsResponse(
          weights = ScoringWeights.DEFAULT,
          schemaVersion = SchemaVersion.CURRENT,
          updatedAt = "",
          source = "DEFAULT",
        )
      }
    }

    val weightsMap = (raw["weights"] as? Map<*, *>) ?: raw
    val weightsJson = anyMapToJsonObject(weightsMap)
    val parsed =
      runCatching {
        val candidate = jsonCodec.decodeFromJsonElement(ScoringWeights.serializer(), weightsJson)
        candidate.validate()
        candidate
      }.getOrElse { ScoringWeights.DEFAULT }

    val schemaVersion = (raw["schemaVersion"] as? Number)?.toInt() ?: SchemaVersion.CURRENT
    val updatedAt = raw["updatedAt"]?.toString().orEmpty()
    return ScoringWeightsResponse(
      weights = parsed,
      schemaVersion = schemaVersion,
      updatedAt = updatedAt,
      source = "FIRESTORE",
    )
  }

  /**
   * Validates and persists updated [ScoringWeights] to Firestore `meta/scoring-weights`.
   *
   * @param weights New [ScoringWeights] configuration.
   * @return Persisted [ScoringWeightsResponse].
   * @throws IllegalArgumentException if [weights] fails validation.
   */
  public fun saveScoringConfig(weights: ScoringWeights): ScoringWeightsResponse {
    weights.validate()
    val nowIso = Instant.now().toString()
    val weightsObj = jsonCodec.encodeToJsonElement(weights).jsonObject
    val payload =
      mapOf<String, Any?>(
        "weights" to jsonObjectToFirestoreMap(weightsObj),
        "schemaVersion" to SchemaVersion.CURRENT,
        "updatedAt" to nowIso,
      )
    store.writeDocument(payload)
    return ScoringWeightsResponse(
      weights = weights,
      schemaVersion = SchemaVersion.CURRENT,
      updatedAt = nowIso,
      source = "FIRESTORE",
    )
  }

  /**
   * Deletes any Firestore `meta/scoring-weights` user override so the active Remote Config
   * (or hardcoded) baseline takes effect again.
   *
   * @return Active baseline [ScoringWeightsResponse].
   */
  public fun resetScoringConfig(): ScoringWeightsResponse {
    runCatching { store.deleteDocument() }
    val remoteDefault = remoteConfigService.getDefaultScoringWeightsOrNull()
    return if (remoteDefault != null) {
      ScoringWeightsResponse(
        weights = remoteDefault,
        schemaVersion = SchemaVersion.CURRENT,
        updatedAt = "",
        source = "REMOTE_CONFIG",
      )
    } else {
      ScoringWeightsResponse(
        weights = ScoringWeights.DEFAULT,
        schemaVersion = SchemaVersion.CURRENT,
        updatedAt = "",
        source = "DEFAULT",
      )
    }
  }

  private fun anyMapToJsonObject(raw: Map<*, *>): JsonObject {
    val converted = linkedMapOf<String, JsonElement>()
    for ((k, v) in raw) {
      val key = k?.toString() ?: continue
      converted[key] = anyToJsonElement(v)
    }
    return JsonObject(converted)
  }

  private fun anyToJsonElement(value: Any?): JsonElement = when (value) {
    null -> JsonNull
    is JsonElement -> value
    is Boolean -> JsonPrimitive(value)
    is Number -> JsonPrimitive(value)
    is String -> JsonPrimitive(value)
    is Map<*, *> -> anyMapToJsonObject(value)
    is Iterable<*> -> JsonArray(value.map { anyToJsonElement(it) })
    else -> JsonPrimitive(value.toString())
  }

  private fun jsonObjectToFirestoreMap(obj: JsonObject): Map<String, Any?> =
    obj.mapValues { (_, element) -> jsonElementToFirestoreValue(element) }

  private fun jsonElementToFirestoreValue(element: JsonElement): Any? = when (element) {
    is JsonNull -> {
      null
    }

    is JsonObject -> {
      jsonObjectToFirestoreMap(element)
    }

    is JsonArray -> {
      element.map { jsonElementToFirestoreValue(it) }
    }

    is JsonPrimitive -> {
      when {
        element.isString -> element.content
        element.booleanOrNull != null -> element.booleanOrNull
        element.intOrNull != null -> element.intOrNull
        element.longOrNull != null -> element.longOrNull
        element.doubleOrNull != null -> element.doubleOrNull
        else -> element.content
      }
    }
  }
}
