@file:Suppress("NoUnitReturn")

package dev.fnc314.aijobtracker.backend.routes

import dev.fnc314.aijobtracker.backend.BackendRouteErrors
import dev.fnc314.aijobtracker.backend.scraping.JobScraperService
import dev.fnc314.aijobtracker.backend.service.SkillRegistry
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalDetailRequest
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchQuery
import dev.fnc314.aijobtracker.records.parser.SkillId
import dev.fnc314.aijobtracker.records.parser.SkillToolErrorRecord
import dev.fnc314.aijobtracker.records.parser.SkillToolJson
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.serialization.encodeToString

/**
 * Registers offloaded skill discovery and direct portal execution endpoints (`GET /skills`,
 * `POST /skills/search/{portal}`, `POST /skills/search/{portal}/detail`, and health probes).
 *
 * @param scraperService Registry-driven portal scraping service.
 * @param skillRegistry Type-safe [SkillRegistry] mapping all registered [SkillId]s.
 */
public fun Route.skillRoutes(
  scraperService: JobScraperService = JobScraperService.create(),
  skillRegistry: SkillRegistry = SkillRegistry.create(scraperService),
): Unit {
  get("/skills") {
    BackendRouteErrors.executeRoute(call) {
      call.respondText(
        SkillToolJson.encodeToString(skillRegistry.descriptors()),
        ContentType.Application.Json,
      )
    }
  }

  post("/skills/search/{portal}") {
    BackendRouteErrors.executeRoute(call) {
      val portalId = call.resolvePortalIdOrRespond() ?: return@executeRoute
      val body = call.receiveText()
      val query = if (body.isBlank()) {
        PortalSearchQuery()
      } else {
        SkillToolJson.decodeFromString(PortalSearchQuery.serializer(), body)
      }
      val result = scraperService.searchPortal(portalId, query)
      call.respondText(SkillToolJson.encodeToString(result), ContentType.Application.Json)
    }
  }

  post("/skills/search/{portal}/detail") {
    BackendRouteErrors.executeRoute(call) {
      val portalId = call.resolvePortalIdOrRespond() ?: return@executeRoute
      val body = call.receiveText()
      val detailReq = SkillToolJson.decodeFromString(PortalDetailRequest.serializer(), body)
      try {
        val result = scraperService.detail(portalId, detailReq.target, detailReq.id)
        call.respondText(SkillToolJson.encodeToString(result), ContentType.Application.Json)
      } catch (unsupported: UnsupportedOperationException) {
        call.respondSkillError(
          status = HttpStatusCode.NotImplemented,
          code = "DETAIL_UNSUPPORTED",
          message = unsupported.message ?: "Portal '${portalId.slug}' does not support detail lookups.",
          skillId = portalId,
        )
      }
    }
  }

  get("/skills/search/health") {
    BackendRouteErrors.executeRoute(call) {
      handleAllOrFilteredHealth(call, scraperService)
    }
  }

  get("/skills/search/{portal}/health") {
    BackendRouteErrors.executeRoute(call) {
      val portalId = call.resolvePortalIdOrRespond() ?: return@executeRoute
      val report = scraperService.checkHealth(setOf(portalId)).first()
      call.respondText(SkillToolJson.encodeToString(report), ContentType.Application.Json)
    }
  }
}

private suspend fun handleAllOrFilteredHealth(call: ApplicationCall, scraperService: JobScraperService) {
  val portalParam = call.request.queryParameters["portal"]?.trim()
  if (portalParam.isNullOrBlank()) {
    val reports = scraperService.checkHealth(null)
    call.respondText(SkillToolJson.encodeToString(reports), ContentType.Application.Json)
    return
  }
  val portalId = SkillId.Search.fromSlugOrNull(portalParam)
  if (portalId == null) {
    call.respondSkillError(
      status = HttpStatusCode.BadRequest,
      code = "UNKNOWN_PORTAL",
      message = "Unknown portal identifier '$portalParam'.",
    )
    return
  }
  val report = scraperService.checkHealth(setOf(portalId)).first()
  call.respondText(SkillToolJson.encodeToString(report), ContentType.Application.Json)
}

private suspend fun ApplicationCall.resolvePortalIdOrRespond(): SkillId.Search? {
  val rawPortal = parameters["portal"].orEmpty()
  val resolved = SkillId.Search.fromSlugOrNull(rawPortal)
  if (resolved == null) {
    respondSkillError(
      status = HttpStatusCode.BadRequest,
      code = "UNKNOWN_PORTAL",
      message = "Unknown portal identifier '$rawPortal'.",
    )
  }
  return resolved
}

private suspend fun ApplicationCall.respondSkillError(
  status: HttpStatusCode,
  code: String,
  message: String,
  skillId: SkillId? = null,
) {
  val payload = SkillToolErrorRecord(
    error = message,
    code = code,
    skillId = skillId,
    retryable = false,
  )
  respondText(
    SkillToolJson.encodeToString(payload),
    ContentType.Application.Json,
    status = status,
  )
}
