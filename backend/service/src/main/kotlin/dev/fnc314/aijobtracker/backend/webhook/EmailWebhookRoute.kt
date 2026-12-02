package dev.fnc314.aijobtracker.backend.webhook

import com.google.cloud.firestore.FirestoreException
import com.google.firebase.FirebaseException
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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Base64
import java.util.concurrent.ExecutionException

/**
 * Registers the Composio trigger webhook endpoint.
 *
 * This endpoint receives real-time email triggers (like GMAIL_EMAIL_SENT_TRIGGER
 * or inbound push notifications) from Composio/PubSub and triggers
 * the corresponding logic in BackendService.
 */
public fun Route.emailWebhookRoute(): Route =
  post("/webhook/composio") {
    BackendRouteErrors.executeRoute(
      call = call,
      onErrorPayload = { error ->
        System.err.println("Error processing Composio webhook (${error::class.simpleName}): ${error.message}")
        BackendRouteErrors.defaultErrorJson(error)
      },
    ) {
      val bodyText = call.receiveText()
      val jsonElement = Json.parseToJsonElement(bodyText).jsonObject
      val payloadToProcess = unwrapPubSubPayload(jsonElement)
      val triggerName = payloadToProcess["trigger_name"]?.jsonPrimitive?.contentOrNull

      when (triggerName) {
        "GMAIL_EMAIL_SENT_TRIGGER" -> handleEmailSentTrigger(call, payloadToProcess)
        else -> {
          println("Received generic Composio webhook. Trigger: ${triggerName ?: "UNKNOWN"}")
          call.respondText(
            """{"status":"OK","message":"Trigger received but no specific handler implemented yet."}""",
            ContentType.Application.Json,
            status = HttpStatusCode.OK,
          )
        }
      }
    }
  }

private fun unwrapPubSubPayload(jsonElement: JsonObject): JsonObject {
  if (!jsonElement.containsKey("message")) return jsonElement
  val messageObj = jsonElement["message"]?.jsonObject
  val dataBase64 = messageObj?.get("data")?.jsonPrimitive?.contentOrNull ?: return jsonElement
  val decodedData = Base64.getDecoder().decode(dataBase64).toString(Charsets.UTF_8)
  return Json.parseToJsonElement(decodedData).jsonObject
}

private suspend fun handleEmailSentTrigger(
  call: ApplicationCall,
  payload: JsonObject,
) {
  val payloadData = payload["payload"]?.jsonObject ?: payload
  val threadId = payloadData["thread_id"]?.jsonPrimitive?.contentOrNull
  val messageId = payloadData["message_id"]?.jsonPrimitive?.contentOrNull
  val recipients = payloadData["recipients"]?.jsonPrimitive?.contentOrNull ?: ""
  val subject = payloadData["subject"]?.jsonPrimitive?.contentOrNull ?: ""
  val timestamp = payloadData["message_timestamp"]?.jsonPrimitive?.contentOrNull

  println("Processing GMAIL_EMAIL_SENT_TRIGGER for messageId=$messageId, threadId=$threadId")

  val candidate = BackendService.DiscoveryCandidate(
    company = "Unknown (Inbound Hook)",
    companyId = "unknown-hook",
    role = "Unknown Role",
    status = "APPLIED",
    messageId = messageId ?: "unknown",
    subject = subject,
    sender = recipients,
    receivedAt = timestamp,
    confidence = "LOW",
    relatedMessageIds = listOfNotNull(messageId),
    sourceLabel = "Webhook Outbound",
  )

  val stagedCount = stageCandidateSafely(candidate)
  if (stagedCount != null) {
    println("Staged $stagedCount proposals from GMAIL_EMAIL_SENT_TRIGGER.")
    call.respondText(
      """{"status":"OK","message":"Processed GMAIL_EMAIL_SENT_TRIGGER successfully. Staged $stagedCount proposals."}""",
      ContentType.Application.Json,
      status = HttpStatusCode.OK,
    )
  } else {
    call.respondText(
      """{"status":"ERROR","message":"Error staging proposals for outbound email"}""",
      ContentType.Application.Json,
      status = HttpStatusCode.InternalServerError,
    )
  }
}

private fun stageCandidateSafely(candidate: BackendService.DiscoveryCandidate): Int? =
  try {
    val result = BackendService.stageDiscoveryProposals(listOf(candidate))
    (result["staged"] as? Number)?.toInt() ?: 0
  } catch (e: FirestoreException) {
    System.err.println("Error staging proposals for outbound email: ${e.message}")
    null
  } catch (e: FirebaseException) {
    System.err.println("Error staging proposals for outbound email: ${e.message}")
    null
  } catch (e: ExecutionException) {
    System.err.println("Error staging proposals for outbound email: ${e.message}")
    null
  } catch (e: InterruptedException) {
    Thread.currentThread().interrupt()
    System.err.println("Error staging proposals for outbound email: ${e.message}")
    null
  } catch (e: IllegalArgumentException) {
    System.err.println("Error staging proposals for outbound email: ${e.message}")
    null
  } catch (e: IllegalStateException) {
    System.err.println("Error staging proposals for outbound email: ${e.message}")
    null
  }
