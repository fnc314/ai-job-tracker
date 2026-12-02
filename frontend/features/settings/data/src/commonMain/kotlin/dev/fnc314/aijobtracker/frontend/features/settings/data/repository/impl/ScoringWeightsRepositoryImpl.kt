package dev.fnc314.aijobtracker.frontend.features.settings.data.repository.impl

import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringConfigRecord
import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringWeights
import dev.fnc314.aijobtracker.frontend.core.data.source.DataResult
import dev.fnc314.aijobtracker.frontend.core.data.source.MapRemoteRecord
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteRecord
import dev.fnc314.aijobtracker.frontend.core.network.RemoteNetworkConfig
import dev.fnc314.aijobtracker.frontend.features.settings.domain.repository.ScoringWeightsRepository
import io.ktor.client.HttpClient
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.io.IOException
import kotlinx.serialization.SerializationException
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
import kotlin.time.Clock

private const val META_COLLECTION = "meta"
private const val SCORING_WEIGHTS_DOC = "scoring-weights"
private const val CURRENT_SCHEMA_VERSION = 15

internal class ScoringWeightsRepositoryImpl(
  private val remoteDataSource: RemoteDataSource? = null,
  private val httpClient: HttpClient? = null,
) : ScoringWeightsRepository {
  private val jsonCodec: Json =
    Json {
      ignoreUnknownKeys = true
      encodeDefaults = true
    }

  private val _scoringWeights = MutableStateFlow(ScoringWeights.DEFAULT)
  override val scoringWeights: StateFlow<ScoringWeights> = _scoringWeights.asStateFlow()

  private val _isLoading = MutableStateFlow(false)
  override val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

  private val _isSaving = MutableStateFlow(false)
  override val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

  private val _errorMessage = MutableStateFlow<String?>(null)
  override val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

  override suspend fun refresh(): Result<ScoringWeights> =
    runWithErrorState(flag = _isLoading, defaultErrorMessage = "Failed to load scoring weights") {
      val loaded =
        fetchFromRemoteDocument()
          ?: fetchFromBackendHttp()
          ?: ScoringWeights.DEFAULT
      _scoringWeights.value = loaded
      loaded
    }

  override suspend fun updateWeights(weights: ScoringWeights): Result<ScoringWeights> {
    val validationErrors = weights.validate()
    if (validationErrors.isNotEmpty()) {
      val message = validationErrors.joinToString("; ")
      _errorMessage.value = message
      return Result.failure(IllegalArgumentException(message))
    }

    return runWithErrorState(flag = _isSaving, defaultErrorMessage = "Failed to save scoring weights") {
      val persisted =
        saveViaRemoteDocument(weights) ||
          saveViaBackendHttp(weights) ||
          (remoteDataSource == null && (httpClient == null || RemoteNetworkConfig.baseUrl.isBlank()))

      if (!persisted) {
        error("Failed to persist scoring weights to Firestore or backend")
      }

      _scoringWeights.value = weights
      weights
    }
  }

  private suspend fun runWithErrorState(
    flag: MutableStateFlow<Boolean>,
    defaultErrorMessage: String,
    block: suspend () -> ScoringWeights,
  ): Result<ScoringWeights> {
    flag.value = true
    _errorMessage.value = null
    return try {
      Result.success(block())
    } catch (e: CancellationException) {
      throw e
    } catch (e: IOException) {
      recordFailure(e, defaultErrorMessage)
    } catch (e: ResponseException) {
      recordFailure(e, defaultErrorMessage)
    } catch (e: SerializationException) {
      recordFailure(e, defaultErrorMessage)
    } catch (e: IllegalStateException) {
      recordFailure(e, defaultErrorMessage)
    } catch (e: IllegalArgumentException) {
      recordFailure(e, defaultErrorMessage)
    } finally {
      flag.value = false
    }
  }

  private fun recordFailure(
    error: Throwable,
    fallbackMessage: String,
  ): Result<ScoringWeights> {
    _errorMessage.value = error.message ?: fallbackMessage
    return Result.failure(error)
  }

  override suspend fun resetToDefaults(): Result<ScoringWeights> = updateWeights(ScoringWeights.DEFAULT)

  private suspend fun fetchFromRemoteDocument(): ScoringWeights? {
    val source = remoteDataSource ?: return null
    val doc: RemoteRecord =
      runCatching {
        source.getDocument(META_COLLECTION, SCORING_WEIGHTS_DOC)
      }.getOrNull() ?: return null

    val rawWeights = (doc.fields["weights"] as? Map<*, *>) ?: doc.fields
    val jsonObj = anyMapToJsonObject(rawWeights)
    return runCatching {
      val decoded = jsonCodec.decodeFromJsonElement(ScoringWeights.serializer(), jsonObj)
      if (decoded.validate().isEmpty()) decoded else null
    }.getOrNull()
  }

  private suspend fun fetchFromBackendHttp(): ScoringWeights? {
    val client = httpClient ?: return null
    val baseUrl = RemoteNetworkConfig.baseUrl
    if (baseUrl.isBlank()) return null

    return runCatching {
      val response =
        client.get("$baseUrl/settings/scoring-weights") {
          RemoteNetworkConfig.apiKey?.takeIf { it.isNotBlank() }?.let { key ->
            header(RemoteNetworkConfig.API_KEY_HEADER, key)
          }
        }
      if (!response.status.isSuccess()) return@runCatching null
      val bodyText = response.bodyAsText()
      val record = jsonCodec.decodeFromString(ScoringConfigRecord.serializer(), bodyText)
      if (record.weights.validate().isEmpty()) record.weights else null
    }.getOrNull()
  }

  private suspend fun saveViaRemoteDocument(weights: ScoringWeights): Boolean {
    val source = remoteDataSource ?: return false
    val nowIso = Clock.System.now().toString()
    val weightsJson = jsonCodec.encodeToJsonElement(weights).jsonObject
    val payload =
      mapOf<String, Any?>(
        "weights" to jsonObjectToMap(weightsJson),
        "schemaVersion" to CURRENT_SCHEMA_VERSION,
        "updatedAt" to nowIso,
      )
    return runCatching {
      source.setDocument(
        META_COLLECTION,
        SCORING_WEIGHTS_DOC,
        MapRemoteRecord(id = SCORING_WEIGHTS_DOC, fields = payload),
      ) is DataResult.Success
    }.getOrDefault(false)
  }

  private suspend fun saveViaBackendHttp(weights: ScoringWeights): Boolean {
    val client = httpClient ?: return false
    val baseUrl = RemoteNetworkConfig.baseUrl
    if (baseUrl.isBlank()) return false

    val payloadJson =
      jsonCodec.encodeToString(
        ScoringConfigRecord.serializer(),
        ScoringConfigRecord(
          weights = weights,
          schemaVersion = CURRENT_SCHEMA_VERSION,
          updatedAt = Clock.System.now().toString(),
        ),
      )
    return runCatching {
      val response =
        client.put("$baseUrl/settings/scoring-weights") {
          contentType(ContentType.Application.Json)
          RemoteNetworkConfig.apiKey?.takeIf { it.isNotBlank() }?.let { key ->
            header(RemoteNetworkConfig.API_KEY_HEADER, key)
          }
          setBody(payloadJson)
        }
      response.status.isSuccess()
    }.getOrDefault(false)
  }

  private fun anyMapToJsonObject(raw: Map<*, *>): JsonObject {
    val map = linkedMapOf<String, JsonElement>()
    for ((k, v) in raw) {
      val key = k?.toString() ?: continue
      map[key] = anyToJsonElement(v)
    }
    return JsonObject(map)
  }

  private fun anyToJsonElement(value: Any?): JsonElement =
    when (value) {
      null -> JsonNull
      is JsonElement -> value
      is Boolean -> JsonPrimitive(value)
      is Number -> JsonPrimitive(value)
      is String -> JsonPrimitive(value)
      is Map<*, *> -> anyMapToJsonObject(value)
      is Iterable<*> -> JsonArray(value.map { anyToJsonElement(it) })
      else -> JsonPrimitive(value.toString())
    }

  private fun jsonObjectToMap(obj: JsonObject): Map<String, Any?> =
    obj.mapValues { (_, element) -> jsonElementToValue(element) }

  private fun jsonElementToValue(element: JsonElement): Any? =
    when (element) {
      is JsonNull -> {
        null
      }

      is JsonObject -> {
        jsonObjectToMap(element)
      }

      is JsonArray -> {
        element.map { jsonElementToValue(it) }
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
