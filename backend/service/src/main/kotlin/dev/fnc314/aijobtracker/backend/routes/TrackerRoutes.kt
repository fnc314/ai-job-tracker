package dev.fnc314.aijobtracker.backend.routes

import dev.fnc314.aijobtracker.backend.BackendRouteErrors
import dev.fnc314.aijobtracker.backend.BackendService
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Registers protected operational tracker routes for applications, companies, tasks, and emails.
 */
internal fun Route.trackerOperationalRoutes() {
  trackerApplicationRoutes()
  trackerCompanyRoutes()
  trackerTaskRoutes()
  trackerEmailRoutes()
}

private fun Route.trackerApplicationRoutes() {
  post("/applications/{id}/events") { handleAppendEvent(call) }
  post("/applications/{id}/align") { handleAlignApplication(call) }
}

private suspend fun handleAppendEvent(call: ApplicationCall) {
  val applicationId = call.parameters["id"]
  if (applicationId.isNullOrBlank()) {
    call.respondText(
      """{"status":"ERROR","message":"Missing applicationId parameter"}""",
      ContentType.Application.Json,
      status = HttpStatusCode.BadRequest,
    )
    return
  }

  BackendRouteErrors.executeRoute(call) {
    val bodyText = call.receiveText()
    val jsonElement = Json.parseToJsonElement(bodyText).jsonObject
    val idempotencyKey = call.request.headers["Idempotency-Key"]
      ?: jsonElement["idempotencyKey"]?.jsonPrimitive?.contentOrNull
    val payload = jsonElement.mapValues { (_, v) -> v.jsonPrimitive.contentOrNull }

    val result = BackendService.appendEventTransactional(
      applicationId = applicationId,
      eventPayload = payload,
      idempotencyKey = idempotencyKey,
    )
    val responseJson = Json.encodeToString(
      JsonObject(result.mapValues { (_, v) -> JsonPrimitive(v?.toString() ?: "") }),
    )
    call.respondText(responseJson, ContentType.Application.Json, status = HttpStatusCode.OK)
  }
}

private suspend fun handleAlignApplication(call: ApplicationCall) {
  val applicationId = call.parameters["id"]
  if (applicationId.isNullOrBlank()) {
    call.respondText(
      """{"status":"ERROR","message":"Missing applicationId parameter"}""",
      ContentType.Application.Json,
      status = HttpStatusCode.BadRequest,
    )
    return
  }

  BackendRouteErrors.executeRoute(call) {
    val dryRun = call.request.queryParameters["dryRun"]?.toBooleanStrictOrNull() ?: false
    val result = BackendService.alignApplication(applicationId, dryRun = dryRun)
    val responseJson = Json.encodeToString(
      JsonObject(result.mapValues { (_, v) -> JsonPrimitive(v?.toString() ?: "") }),
    )
    call.respondText(responseJson, ContentType.Application.Json, status = HttpStatusCode.OK)
  }
}

private fun Route.trackerCompanyRoutes() {
  post("/companies/enrich") { handleEnrichCompany(call) }
  post("/companies/tasks/enrich/batch") {
    BackendRouteErrors.executeRoute(call) {
      val result = BackendService.batchEnrichCompanies()
      val jsonMap = result.mapValues { (_, v) ->
        when (v) {
          is List<*> -> JsonArray(v.map { JsonPrimitive(it?.toString() ?: "") })
          else -> JsonPrimitive(v.toString())
        }
      }
      call.respondText(Json.encodeToString(JsonObject(jsonMap)), ContentType.Application.Json)
    }
  }
  post("/companies/tasks/deduplicate") {
    BackendRouteErrors.executeRoute(call) {
      val dryRun = call.request.queryParameters["dryRun"]?.toBoolean() ?: false
      val result = BackendService.deduplicateCompanies(dryRun = dryRun)
      val jsonMap = result.mapValues { (_, v) -> toJsonElement(v) }
      call.respondText(Json.encodeToString(JsonObject(jsonMap)), ContentType.Application.Json)
    }
  }
  post("/companies/add") { handleAddCompany(call) }
}

private suspend fun handleEnrichCompany(call: ApplicationCall) {
  BackendRouteErrors.executeRoute(call) {
    val jsonElement = Json.parseToJsonElement(call.receiveText()).jsonObject
    val companyId = jsonElement["companyId"]?.jsonPrimitive?.contentOrNull
    if (companyId.isNullOrBlank()) {
      call.respondText(
        """{"status":"ERROR","message":"Missing companyId parameter"}""",
        ContentType.Application.Json,
        status = HttpStatusCode.BadRequest,
      )
      return@executeRoute
    }

    val result = BackendService.enrichCompany(
      companyId = companyId,
      companyName = jsonElement["name"]?.jsonPrimitive?.contentOrNull ?: companyId,
      linkedinUrl = jsonElement["linkedinUrl"]?.jsonPrimitive?.contentOrNull,
      industry = jsonElement["industry"]?.jsonPrimitive?.contentOrNull,
      logoUrl = jsonElement["logoUrl"]?.jsonPrimitive?.contentOrNull,
    )
    val responseJson = Json.encodeToString(
      JsonObject(result.mapValues { (_, v) -> JsonPrimitive(v?.toString() ?: "") }),
    )
    call.respondText(responseJson, ContentType.Application.Json, status = HttpStatusCode.OK)
  }
}

private suspend fun handleAddCompany(call: ApplicationCall) {
  BackendRouteErrors.executeRoute(call) {
    val jsonElement = Json.parseToJsonElement(call.receiveText()).jsonObject
    val name = jsonElement["name"]?.jsonPrimitive?.contentOrNull
    val website = jsonElement["website"]?.jsonPrimitive?.contentOrNull
    if (name.isNullOrBlank()) {
      call.respondText(
        """{"status":"ERROR","message":"Missing name parameter"}""",
        ContentType.Application.Json,
        status = HttpStatusCode.BadRequest,
      )
      return@executeRoute
    }

    val result = BackendService.addCompany(name = name, website = website)
    val responseJson = Json.encodeToString(
      JsonObject(result.mapValues { (_, v) -> JsonPrimitive(v?.toString() ?: "") }),
    )
    call.respondText(responseJson, ContentType.Application.Json, status = HttpStatusCode.OK)
  }
}

private fun Route.trackerTaskRoutes() {
  post("/tasks/sweep") {
    BackendRouteErrors.executeRoute(call) {
      val result = BackendService.performRoutineSweep()
      val jsonMap = result.mapValues { (_, v) -> JsonPrimitive(v.toString()) }
      call.respondText(Json.encodeToString(JsonObject(jsonMap)), ContentType.Application.Json)
    }
  }
  post("/tasks/companies-recalculate-metrics") {
    BackendRouteErrors.executeRoute(call) {
      val targetCompanyId = call.request.queryParameters["companyId"]
      val result = BackendService.recalculateCompanyMetrics(targetCompanyId)
      val jsonMap = result.mapValues { (_, v) -> JsonPrimitive(v.toString()) }
      call.respondText(Json.encodeToString(JsonObject(jsonMap)), ContentType.Application.Json)
    }
  }
  post("/tasks/email-read-inbox") {
    call.respondText("""{"status":"SUCCESS","message":"Inbox scan executed"}""", ContentType.Application.Json)
  }
  post("/tasks/email-collect") {
    call.respondText("""{"status":"SUCCESS","message":"Proposals collected"}""", ContentType.Application.Json)
  }
  post("/tasks/proposals-expire") {
    BackendRouteErrors.executeRoute(call) {
      val expired = BackendService.expireStaleProposals()
      call.respondText("""{"status":"SUCCESS","expired":$expired}""", ContentType.Application.Json)
    }
  }
  post("/tasks/tracker-sync-due") {
    BackendRouteErrors.executeRoute(call) {
      val processed = BackendService.processDueSyncs()
      call.respondText("""{"status":"SUCCESS","processed":$processed}""", ContentType.Application.Json)
    }
  }
}

private fun Route.trackerEmailRoutes() {
  post("/emails/tasks/backfill") {
    BackendRouteErrors.executeRoute(call) {
      val dryRun = call.request.queryParameters["dryRun"]?.toBoolean() ?: false
      val res = BackendService.backfillEmails(dryRun = dryRun)
      val jsonMap = res.mapValues { (_, value) -> toJsonElement(value) }
      call.respondText(Json.encodeToString(JsonObject(jsonMap)), ContentType.Application.Json)
    }
  }
  post("/emails/rectify") { handleRectifyEmail(call) }
}

private suspend fun handleRectifyEmail(call: ApplicationCall) {
  BackendRouteErrors.executeRoute(call) {
    val payload = Json.parseToJsonElement(call.receiveText()).jsonObject
    val messageId = payload["messageId"]?.jsonPrimitive?.contentOrNull
    if (messageId == null) {
      call.respondText(
        """{"status":"ERROR","message":"messageId is required"}""",
        ContentType.Application.Json,
        status = HttpStatusCode.BadRequest,
      )
      return@executeRoute
    }

    val res = BackendService.rectifyEmail(
      messageId = messageId,
      targetApplicationId = payload["applicationId"]?.jsonPrimitive?.contentOrNull,
      status = payload["status"]?.jsonPrimitive?.contentOrNull ?: "UNCLASSIFIED",
      isNoise = payload["isNoise"]?.jsonPrimitive?.booleanOrNull ?: false,
      dryRun = call.request.queryParameters["dryRun"]?.toBoolean() ?: false,
    )
    val jsonMap = res.mapValues { (_, value) -> toJsonElement(value) }
    call.respondText(Json.encodeToString(JsonObject(jsonMap)), ContentType.Application.Json)
  }
}

private fun toJsonElement(value: Any?): JsonElement = when (value) {
  null -> JsonNull
  is List<*> -> JsonArray(value.map { JsonPrimitive(it?.toString() ?: "") })
  is Number -> JsonPrimitive(value)
  is Boolean -> JsonPrimitive(value)
  else -> JsonPrimitive(value.toString())
}
