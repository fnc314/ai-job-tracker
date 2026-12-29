package dev.fnc314.aijobtracker.backend.routes

import dev.fnc314.aijobtracker.backend.BackendRouteErrors
import dev.fnc314.aijobtracker.backend.service.RemoteConfigService
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val remoteConfigJson =
  Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

/**
 * Registers authenticated `/config/remote` endpoint serving Firebase Remote Config defaults
 * to Desktop JVM clients.
 *
 * @param service [RemoteConfigService] backing Firebase Admin Remote Config reads.
 */
public fun Route.remoteConfigRoutes(service: RemoteConfigService = RemoteConfigService()) {
  get("/config/remote") {
    BackendRouteErrors.executeRoute(call) {
      val snapshot = service.getRemoteConfig()
      call.respondText(
        remoteConfigJson.encodeToString(snapshot),
        ContentType.Application.Json,
        status = HttpStatusCode.OK,
      )
    }
  }
}
