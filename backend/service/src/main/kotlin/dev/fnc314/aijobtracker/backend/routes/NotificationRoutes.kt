@file:Suppress("NoUnitReturn")

package dev.fnc314.aijobtracker.backend.routes

import com.google.cloud.Timestamp
import com.google.cloud.firestore.SetOptions
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import dev.fnc314.aijobtracker.backend.BackendRouteErrors
import dev.fnc314.aijobtracker.backend.BackendService
import dev.fnc314.aijobtracker.records.DevicePlatform
import dev.fnc314.aijobtracker.records.DeviceRegistrationStatus
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant

private const val MAX_REGISTERED_DEVICES: Int = 5
private const val MAX_HEARTBEAT_HISTORY: Int = 20
private const val BEARER_PREFIX: String = "Bearer "

private val notificationJson = Json {
  ignoreUnknownKeys = true
  encodeDefaults = true
}

/**
 * API response envelope for notification operations.
 *
 * @property status Operation status code or descriptor.
 * @property message Detailed human-readable status explanation.
 * @property details Optional map of additional diagnostic metadata.
 */
@Serializable
public data class NotificationApiResponse(
  public val status: String,
  public val message: String,
  public val details: Map<String, String> = emptyMap(),
)

/**
 * Registers notification endpoints:
 * - `POST /notifications/device/register`
 * - `POST /notifications/device/deregister`
 * - `POST /notifications/device/heartbeat`
 * - `GET /notifications/devices`
 * - `DELETE /notifications/devices`
 */
public fun Route.notificationRoutes(): Unit {
  post("/notifications/device/register") {
    withAuthorizedUid(call) { handleRegisterDevice(call) }
  }
  post("/notifications/device/deregister") {
    withAuthorizedUid(call) { handleDeregisterDevice(call) }
  }
  post("/notifications/device/heartbeat") {
    withAuthorizedUid(call) { handleDeviceHeartbeat(call) }
  }
  get("/notifications/devices") {
    withAuthorizedUid(call) { handleListDevices(call) }
  }
  delete("/notifications/devices") {
    withAuthorizedUid(call) { handlePurgeDevices(call) }
  }
}

private suspend inline fun withAuthorizedUid(call: ApplicationCall, crossinline block: suspend () -> Unit) {
  if (extractUid(call) == null) {
    call.respondText(
      notificationJson.encodeToString(
        NotificationApiResponse("ERROR", "Unauthorized: Valid Firebase ID token or API key required"),
      ),
      ContentType.Application.Json,
      status = HttpStatusCode.Unauthorized,
    )
    return
  }
  block()
}

private suspend fun handleRegisterDevice(call: ApplicationCall) {
  BackendRouteErrors.executeRoute(
    call = call,
    onErrorPayload = { error ->
      notificationJson.encodeToString(NotificationApiResponse("ERROR", error.message ?: "Failed to register device"))
    },
  ) {
    val json = Json.parseToJsonElement(call.receiveText()).jsonObject
    val installationId = extractInstallationId(json)
    val token = json["token"]?.jsonPrimitive?.contentOrNull?.trim()
    val platformStr = json["platform"]?.jsonPrimitive?.contentOrNull?.trim() ?: "DEVICE_PLATFORM_ANDROID"

    if (installationId.isNullOrBlank() || token.isNullOrBlank()) {
      respondBadRequest(call, "installationId and token are required")
      return@executeRoute
    }

    val platform = runCatching {
      DevicePlatform.valueOf(
        platformStr,
      )
    }.getOrDefault(DevicePlatform.DEVICE_PLATFORM_ANDROID)
    val installationsCollection = BackendService.remoteDatabase.collection("installations")
    val existingInstallations = installationsCollection.get().get().documents
    val isExistingInstallation = existingInstallations.any { it.id == installationId }

    if (!isExistingInstallation && existingInstallations.size >= MAX_REGISTERED_DEVICES) {
      val oldestInstallation = existingInstallations.minByOrNull { doc ->
        doc.getTimestamp("lastInteractedAt")?.seconds
          ?: doc.getTimestamp("updatedAt")?.seconds
          ?: 0L
      }
      oldestInstallation?.reference?.delete()?.get()
    }

    val now = Timestamp.now()
    val registrationData = mapOf<String, Any>(
      "installationId" to installationId,
      "token" to token,
      "platform" to platform.name,
      "status" to DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_ACTIVE.name,
      "updatedAt" to now,
      "lastInteractedAt" to now,
    )
    installationsCollection.document(installationId).set(registrationData, SetOptions.merge()).get()

    respondNotificationSuccess(
      call = call,
      message = "Installation registered successfully",
      details = mapOf("installationId" to installationId, "platform" to platform.name),
    )
  }
}

private suspend fun handleDeregisterDevice(call: ApplicationCall) {
  BackendRouteErrors.executeRoute(
    call = call,
    onErrorPayload = { error ->
      notificationJson.encodeToString(NotificationApiResponse("ERROR", error.message ?: "Failed to deregister device"))
    },
  ) {
    val json = Json.parseToJsonElement(call.receiveText()).jsonObject
    val installationId = extractInstallationId(json)
    if (installationId.isNullOrBlank()) {
      respondBadRequest(call, "installationId is required")
      return@executeRoute
    }

    val docRef = BackendService.remoteDatabase.collection("installations").document(installationId)
    val deregistrationData = mapOf(
      "status" to DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_DEREGISTERED.name,
      "updatedAt" to Timestamp.now(),
    )
    docRef.set(deregistrationData, SetOptions.merge()).get()
    docRef.delete().get()

    respondNotificationSuccess(
      call = call,
      message = "Installation deregistered successfully",
      details = mapOf("installationId" to installationId),
    )
  }
}

private suspend fun handleDeviceHeartbeat(call: ApplicationCall) {
  BackendRouteErrors.executeRoute(
    call = call,
    onErrorPayload = { error ->
      notificationJson.encodeToString(NotificationApiResponse("ERROR", error.message ?: "Failed to record heartbeat"))
    },
  ) {
    val json = Json.parseToJsonElement(call.receiveText()).jsonObject
    val installationId = extractInstallationId(json)
    if (installationId.isNullOrBlank()) {
      respondBadRequest(call, "installationId is required")
      return@executeRoute
    }

    val epochSeconds = Instant.now().epochSecond
    val now = Timestamp.now()
    val installationDoc = BackendService.remoteDatabase.collection("installations").document(installationId)
    installationDoc.set(mapOf("lastInteractedAt" to now), SetOptions.merge()).get()

    val heartbeatsCol = installationDoc.collection("heartbeats")
    heartbeatsCol.document(epochSeconds.toString()).set(buildHeartbeatData(installationId, json, now)).get()
    trimHeartbeatHistory(heartbeatsCol)

    respondNotificationSuccess(
      call = call,
      message = "Heartbeat recorded successfully",
      details = mapOf("installationId" to installationId, "epoch" to epochSeconds.toString()),
    )
  }
}

private fun buildHeartbeatData(
  installationId: String,
  json: JsonObject,
  now: Timestamp,
): Map<String, Any> {
  val make = json["make"]?.jsonPrimitive?.contentOrNull?.trim() ?: "unknown"
  val model = json["model"]?.jsonPrimitive?.contentOrNull?.trim() ?: "unknown"
  val osVersion = json["osVersion"]?.jsonPrimitive?.contentOrNull?.trim() ?: "unknown"
  val appVersion = json["appVersion"]?.jsonPrimitive?.contentOrNull?.trim() ?: "unknown"
  val targetProposalId = json["targetProposalId"]?.jsonPrimitive?.contentOrNull?.trim()

  val data = mutableMapOf<String, Any>(
    "installationId" to installationId,
    "make" to make,
    "model" to model,
    "osVersion" to osVersion,
    "appVersion" to appVersion,
    "timestamp" to now,
  )
  if (!targetProposalId.isNullOrBlank()) {
    data["targetProposalId"] = targetProposalId
  }
  return data
}

private fun trimHeartbeatHistory(heartbeatsCol: com.google.cloud.firestore.CollectionReference) {
  val existingHeartbeats = heartbeatsCol.orderBy("timestamp").get().get().documents
  if (existingHeartbeats.size > MAX_HEARTBEAT_HISTORY) {
    val excess = existingHeartbeats.size - MAX_HEARTBEAT_HISTORY
    for (i in 0 until excess) {
      existingHeartbeats[i].reference.delete().get()
    }
  }
}

private suspend fun handleListDevices(call: ApplicationCall) {
  BackendRouteErrors.executeRoute(
    call = call,
    onErrorPayload = { error ->
      notificationJson.encodeToString(NotificationApiResponse("ERROR", error.message ?: "Failed to list devices"))
    },
  ) {
    val installations = BackendService.remoteDatabase.collection("installations").get().get().documents
    val deviceList = installations.map { doc ->
      mapOf(
        "installationId" to doc.id,
        "deviceId" to doc.id,
        "platform" to (doc.getString("platform") ?: "UNKNOWN"),
        "status" to (doc.getString("status") ?: "UNKNOWN"),
        "updatedAt" to (doc.getTimestamp("updatedAt")?.toString() ?: ""),
        "lastInteractedAt" to (doc.getTimestamp("lastInteractedAt")?.toString() ?: ""),
      )
    }

    call.respondText(
      Json.encodeToString(deviceList),
      ContentType.Application.Json,
      status = HttpStatusCode.OK,
    )
  }
}

private suspend fun handlePurgeDevices(call: ApplicationCall) {
  BackendRouteErrors.executeRoute(
    call = call,
    onErrorPayload = { error ->
      notificationJson.encodeToString(NotificationApiResponse("ERROR", error.message ?: "Failed to purge devices"))
    },
  ) {
    val installations = BackendService.remoteDatabase.collection("installations").get().get().documents
    for (doc in installations) {
      doc.reference.delete().get()
    }

    respondNotificationSuccess(
      call = call,
      message = "All installations purged",
      details = mapOf("count" to installations.size.toString()),
    )
  }
}

private fun extractInstallationId(json: JsonObject): String? =
  json["installationId"]?.jsonPrimitive?.contentOrNull?.trim()
    ?: json["deviceId"]?.jsonPrimitive?.contentOrNull?.trim()

private suspend fun respondBadRequest(call: ApplicationCall, message: String) {
  call.respondText(
    notificationJson.encodeToString(NotificationApiResponse("ERROR", message)),
    ContentType.Application.Json,
    status = HttpStatusCode.BadRequest,
  )
}

private suspend fun respondNotificationSuccess(
  call: ApplicationCall,
  message: String,
  details: Map<String, String>,
) {
  call.respondText(
    notificationJson.encodeToString(
      NotificationApiResponse(
        status = "SUCCESS",
        message = message,
        details = details,
      ),
    ),
    ContentType.Application.Json,
    status = HttpStatusCode.OK,
  )
}

private fun extractUid(call: ApplicationCall): String? {
  BackendService.initFirebaseApp()
  val authHeader = call.request.headers["Authorization"]?.trim()
  if (authHeader?.startsWith(BEARER_PREFIX, ignoreCase = true) == true) {
    val token = authHeader.substring(BEARER_PREFIX.length).trim()
    return try {
      FirebaseAuth.getInstance().verifyIdToken(token).uid
    } catch (_: FirebaseAuthException) {
      resolveApiKeyFallbackUid(call)
    } catch (_: FirebaseException) {
      resolveApiKeyFallbackUid(call)
    } catch (_: IllegalArgumentException) {
      resolveApiKeyFallbackUid(call)
    } catch (_: IllegalStateException) {
      resolveApiKeyFallbackUid(call)
    }
  }
  return resolveApiKeyFallbackUid(call)
}

private fun resolveApiKeyFallbackUid(call: ApplicationCall): String? {
  val apiKey = call.request.headers["X-Api-Key"]?.trim()
  val expectedKey = System.getenv("JOB_TRACKER_API_KEY")?.trim()
  return if (!apiKey.isNullOrBlank() && (expectedKey.isNullOrBlank() || apiKey == expectedKey)) {
    "admin-user"
  } else {
    null
  }
}
