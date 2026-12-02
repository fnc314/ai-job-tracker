package dev.fnc314.aijobtracker.frontend.cli.commands

import dev.fnc314.aijobtracker.backend.ranking.ScoringWeights
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.InputStream
import java.util.concurrent.TimeUnit

/**
 * Origin from which active [ScoringWeights] were loaded for CLI ranking.
 */
internal enum class WeightsSource {
  /** Explicit `--weights` JSON argument supplied by caller. */
  CLI_OVERRIDE,

  /** Live Firestore `meta/scoring-weights` document. */
  FIRESTORE,

  /** Packaged classpath `/scoring-weights-snapshot.json` captured at build time. */
  JAR_SNAPSHOT,

  /** Built-in [ScoringWeights.DEFAULT] fallback. */
  BUILTIN_DEFAULT,
}

/**
 * Loaded [ScoringWeights] paired with provenance metadata for diagnostic logging.
 */
internal data class LoadedWeights(
  val weights: ScoringWeights,
  val source: WeightsSource,
  val detail: String,
)

/**
 * Resolves [ScoringWeights] using the 4-tier fallback chain:
 * 1. Explicit `--weights` / `--ignore-location` CLI overrides
 * 2. Live Firestore `meta/scoring-weights` (auto-loaded unless `--offline`)
 * 3. JAR classpath resource `/scoring-weights-snapshot.json` captured during build
 * 4. Built-in [ScoringWeights.DEFAULT]
 */
internal object ScoringWeightsLoader {
  private const val SNAPSHOT_RESOURCE = "/scoring-weights-snapshot.json"
  private const val FIRESTORE_TIMEOUT_SECONDS = 4L

  private val lenientJson =
    Json {
      ignoreUnknownKeys = true
      encodeDefaults = true
    }

  internal fun load(
    weightsJson: String? = null,
    ignoreLocation: Boolean = false,
    offline: Boolean = false,
    firestoreProvider: () -> ScoringWeights? = ::fetchFromFirestore,
    snapshotOpener: () -> InputStream? = { ScoringWeightsLoader::class.java.getResourceAsStream(SNAPSHOT_RESOURCE) },
  ): LoadedWeights {
    val explicitCli =
      weightsJson?.takeIf { it.isNotBlank() }?.let { raw ->
        val parsed = parseWeightsPayload(raw)
        parsed.validate()
        LoadedWeights(
          weights = parsed,
          source = WeightsSource.CLI_OVERRIDE,
          detail = "--weights JSON argument",
        )
      }

    val resolved =
      explicitCli ?: loadBaseWithoutCliOverride(
        offline = offline,
        firestoreProvider = firestoreProvider,
        snapshotOpener = snapshotOpener,
      )

    return if (ignoreLocation) {
      resolved.copy(
        weights =
          resolved.weights.copy(
            location = resolved.weights.location.copy(override = true),
          ),
        detail = "${resolved.detail} + --ignore-location",
      )
    } else {
      resolved
    }
  }

  private fun loadBaseWithoutCliOverride(
    offline: Boolean,
    firestoreProvider: () -> ScoringWeights?,
    snapshotOpener: () -> InputStream?,
  ): LoadedWeights {
    if (!offline) {
      val remoteWeights = runCatching { firestoreProvider() }.getOrNull()
      if (remoteWeights != null) {
        return LoadedWeights(
          weights = remoteWeights,
          source = WeightsSource.FIRESTORE,
          detail = "meta/scoring-weights",
        )
      }
    }

    val snapshotWeights =
      runCatching {
        snapshotOpener()?.use { stream ->
          val text = stream.bufferedReader().readText()
          parseWeightsPayload(text).also { it.validate() }
        }
      }.getOrNull()

    if (snapshotWeights != null) {
      val reason = if (offline) "offline snapshot resource" else "Firestore unavailable, snapshot resource"
      return LoadedWeights(
        weights = snapshotWeights,
        source = WeightsSource.JAR_SNAPSHOT,
        detail = reason,
      )
    }

    return LoadedWeights(
      weights = ScoringWeights.DEFAULT,
      source = WeightsSource.BUILTIN_DEFAULT,
      detail = "built-in defaults",
    )
  }

  internal fun parseWeightsPayload(rawJson: String): ScoringWeights {
    val root = lenientJson.parseToJsonElement(rawJson).jsonObject
    val targetObj = root["weights"]?.jsonObject ?: root
    return ScoringWeights.fromJson(targetObj.toString())
  }

  private fun fetchFromFirestore(): ScoringWeights? {
    val snapshot =
      RemoteDataSourceProvider.remote
        .collection("meta")
        .document("scoring-weights")
        .get()
        .get(FIRESTORE_TIMEOUT_SECONDS, TimeUnit.SECONDS)

    if (!snapshot.exists()) return null
    val data = snapshot.data ?: return null
    val weightsMap = (data["weights"] as? Map<*, *>) ?: data
    val jsonObj = anyMapToJsonObject(weightsMap)
    return ScoringWeights.fromJson(jsonObj.toString()).also { it.validate() }
  }

  private fun anyMapToJsonObject(raw: Map<*, *>): JsonObject {
    val converted = linkedMapOf<String, JsonElement>()
    for ((k, v) in raw) {
      val key = k?.toString() ?: continue
      converted[key] = anyToJsonElement(v)
    }
    return JsonObject(converted)
  }

  private fun anyToJsonElement(value: Any?): JsonElement =
    when (value) {
      null -> JsonNull
      is Boolean -> JsonPrimitive(value)
      is Number -> JsonPrimitive(value)
      is String -> JsonPrimitive(value)
      is Map<*, *> -> anyMapToJsonObject(value)
      is Iterable<*> -> JsonArray(value.map { anyToJsonElement(it) })
      else -> JsonPrimitive(value.toString())
    }
}
