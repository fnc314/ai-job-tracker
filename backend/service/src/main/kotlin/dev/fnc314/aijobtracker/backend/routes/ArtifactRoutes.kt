package dev.fnc314.aijobtracker.backend.routes

import com.google.firebase.cloud.StorageClient
import dev.fnc314.aijobtracker.backend.BackendRouteErrors
import dev.fnc314.aijobtracker.backend.BackendService
import dev.fnc314.aijobtracker.backend.security.ApiKeyAuthSettings
import dev.fnc314.aijobtracker.backend.security.ArtifactLinkToken
import dev.fnc314.aijobtracker.records.parser.SubmissionImmutableException
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant

private val artifactJson = Json {
  ignoreUnknownKeys = true
  encodeDefaults = true
}

/**
 * Registers application artifact generation, status, signed-link, and content routes.
 */
public fun Route.artifactRoutes() {
  artifactRoutes { bucketName, blobPath ->
    loadArtifactContentFromStorage(bucketName, blobPath)
  }
}

/**
 * Registers artifact routes using an injectable [loadArtifactContent] loader for testing and storage decoupling.
 */
internal fun Route.artifactRoutes(loadArtifactContent: suspend (bucketName: String, blobPath: String) -> ByteArray?) {
  post("/artifacts/create") {
    handleCreateArtifact(call)
  }

  get("/artifacts/jobs/{jobId}") {
    handleGetArtifactJob(call)
  }

  get("/artifacts/content") {
    handleGetArtifactContent(call, loadArtifactContent)
  }

  get("/artifacts/link") {
    handleGetArtifactLink(call)
  }
}

private suspend fun handleGetArtifactLink(call: ApplicationCall) {
  val rawUrl = call.request.queryParameters["url"]?.trim().orEmpty()
  if (!isValidGcsUrl(rawUrl)) {
    call.respondText("Missing or invalid gs:// url", status = HttpStatusCode.BadRequest)
    return
  }

  val secret = ApiKeyAuthSettings.keyProvider()?.trim()?.takeIf { it.isNotEmpty() }
  if (secret == null) {
    call.respondText("Artifact link signing is not configured", status = HttpStatusCode.ServiceUnavailable)
    return
  }

  val expiresAt = Instant.now().epochSecond + ArtifactLinkToken.LIFETIME_SECONDS
  val signature = ArtifactLinkToken.sign(rawUrl, expiresAt, secret)
  val signedPath = "/artifacts/content?url=${rawUrl.encodeURLParameter()}&expires=$expiresAt&signature=$signature"
  call.respondText(signedPath, ContentType.Text.Plain)
}

private suspend fun handleGetArtifactContent(
  call: ApplicationCall,
  loadArtifactContent: suspend (bucketName: String, blobPath: String) -> ByteArray?,
) {
  BackendRouteErrors.executeRoute(call) {
    val rawUrl = call.request.queryParameters["url"]?.trim().orEmpty()
    if (!rawUrl.startsWith("gs://")) {
      call.respondText("Missing or invalid gs:// url", status = HttpStatusCode.BadRequest)
      return@executeRoute
    }
    val withoutScheme = rawUrl.removePrefix("gs://")
    val slashIdx = withoutScheme.indexOf('/')
    if (slashIdx <= 0 || slashIdx == withoutScheme.lastIndex) {
      call.respondText("Malformed gs:// url", status = HttpStatusCode.BadRequest)
      return@executeRoute
    }

    val expiresAt = call.request.queryParameters["expires"]
    val signature = call.request.queryParameters["signature"]
    if (expiresAt != null || signature != null) {
      val secret = ApiKeyAuthSettings.keyProvider()?.trim().orEmpty()
      if (secret.isBlank() || signature.isNullOrBlank() ||
        !ArtifactLinkToken.isValid(rawUrl, expiresAt.orEmpty(), signature, secret, Instant.now().epochSecond)
      ) {
        call.respondText("Invalid or expired artifact link", status = HttpStatusCode.Forbidden)
        return@executeRoute
      }
    }

    val bucketName = withoutScheme.substring(0, slashIdx)
    val blobPath = withoutScheme.substring(slashIdx + 1)
    val content = loadArtifactContent(bucketName, blobPath)
    if (content == null) {
      call.respondText("Artifact not found", status = HttpStatusCode.NotFound)
      return@executeRoute
    }
    val contentType = when {
      blobPath.endsWith(".pdf", ignoreCase = true) -> ContentType.Application.Pdf
      blobPath.endsWith(".md", ignoreCase = true) -> ContentType.Text.Plain
      else -> ContentType.Application.OctetStream
    }
    call.respondBytes(content, contentType = contentType)
  }
}

private fun loadArtifactContentFromStorage(bucketName: String, blobPath: String): ByteArray? {
  BackendService.initFirebaseApp()
  val blob = StorageClient.getInstance().bucket(bucketName).get(blobPath)
  return if (blob != null && blob.exists()) {
    blob.getContent()
  } else {
    null
  }
}

private fun isValidGcsUrl(url: String): Boolean {
  if (!url.startsWith("gs://")) {
    return false
  }
  val withoutScheme = url.removePrefix("gs://")
  val slashIndex = withoutScheme.indexOf('/')
  return slashIndex > 0 && slashIndex != withoutScheme.lastIndex
}

private suspend fun handleCreateArtifact(call: ApplicationCall) {
  BackendRouteErrors.executeRoute(call) {
    try {
      val body = call.receiveText()
      val payload = if (body.isNotBlank()) {
        artifactJson.parseToJsonElement(body).jsonObject
      } else {
        null
      }
      val applicationId = payload?.get("applicationId")?.jsonPrimitive?.contentOrNull ?: ""
      val company = payload?.get("company")?.jsonPrimitive?.contentOrNull ?: "Target Company"
      val role = payload?.get("role")?.jsonPrimitive?.contentOrNull
        ?: payload?.get("title")?.jsonPrimitive?.contentOrNull
        ?: "Principal Android Engineer"
      val postingText = payload?.get("postingText")?.jsonPrimitive?.contentOrNull
        ?: payload?.get("text")?.jsonPrimitive?.contentOrNull
        ?: ""
      val persist = payload?.get("persist")?.jsonPrimitive?.booleanOrNull ?: true

      val accepted = ApplyPipelineCoordinator.startArtifactGenerationJob(
        applicationId = applicationId,
        company = company,
        role = role,
        postingText = postingText,
        persistToRemote = persist,
      )
      call.respondText(
        artifactJson.encodeToString(accepted),
        ContentType.Application.Json,
        status = HttpStatusCode.Accepted,
      )
    } catch (e: SubmissionImmutableException) {
      val escaped = BackendRouteErrors.escapeJson(e.message.orEmpty())
      call.respondText(
        """{"status":"CONFLICT","error":"SUBMISSION_IMMUTABLE","message":"$escaped"}""",
        ContentType.Application.Json,
        status = HttpStatusCode.Conflict,
      )
    }
  }
}

private suspend fun handleGetArtifactJob(call: ApplicationCall) {
  val jobId = call.parameters["jobId"]
  if (jobId.isNullOrBlank()) {
    call.respondText(
      """{"status":"ERROR","message":"Missing jobId"}""",
      ContentType.Application.Json,
      status = HttpStatusCode.BadRequest,
    )
    return
  }
  val snapshot = ApplyPipelineCoordinator.getJobSnapshot(jobId)
  if (snapshot == null) {
    call.respondText(
      """{"status":"NOT_FOUND","jobId":"$jobId"}""",
      ContentType.Application.Json,
      status = HttpStatusCode.NotFound,
    )
    return
  }
  call.respondText(
    artifactJson.encodeToString(snapshot),
    ContentType.Application.Json,
    status = HttpStatusCode.OK,
  )
}
