package dev.fnc314.aijobtracker.backend.routes

import dev.fnc314.aijobtracker.backend.ranking.ScoringWeights
import dev.fnc314.aijobtracker.backend.service.ScoringConfigRepository
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.put
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

private val settingsJson =
  Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

/**
 * Registers authenticated `/settings/scoring-weights` endpoints for reading and updating
 * dynamic job ranking and multi-factor location weights.
 *
 * @param repository [ScoringConfigRepository] backing Firestore `meta/scoring-weights`.
 */
public fun Route.settingsRoutes(repository: ScoringConfigRepository = ScoringConfigRepository()) {
  get("/settings/scoring-weights") {
    try {
      val config = repository.getScoringConfig()
      call.respondText(
        settingsJson.encodeToString(config),
        ContentType.Application.Json,
        status = HttpStatusCode.OK,
      )
    } catch (e: Exception) {
      call.respondText(
        """{"status":"ERROR","message":"${e.message?.replace("\"", "\\\"").orEmpty()}"}""",
        ContentType.Application.Json,
        status = HttpStatusCode.InternalServerError,
      )
    }
  }

  put("/settings/scoring-weights") {
    try {
      val bodyText = call.receiveText()
      if (bodyText.isBlank()) {
        call.respondText(
          """{"status":"ERROR","message":"Request body cannot be empty"}""",
          ContentType.Application.Json,
          status = HttpStatusCode.BadRequest,
        )
        return@put
      }

      val rootObj = settingsJson.parseToJsonElement(bodyText).jsonObject
      val weightsElement: JsonObject = rootObj["weights"]?.jsonObject ?: rootObj
      val weights = settingsJson.decodeFromJsonElement(ScoringWeights.serializer(), weightsElement)
      val saved = repository.saveScoringConfig(weights)
      call.respondText(
        settingsJson.encodeToString(saved),
        ContentType.Application.Json,
        status = HttpStatusCode.OK,
      )
    } catch (e: IllegalArgumentException) {
      call.respondText(
        """{"status":"ERROR","message":"${e.message?.replace("\"", "\\\"").orEmpty()}"}""",
        ContentType.Application.Json,
        status = HttpStatusCode.BadRequest,
      )
    } catch (e: Exception) {
      call.respondText(
        """{"status":"ERROR","message":"${e.message?.replace("\"", "\\\"").orEmpty()}"}""",
        ContentType.Application.Json,
        status = HttpStatusCode.InternalServerError,
      )
    }
  }
}