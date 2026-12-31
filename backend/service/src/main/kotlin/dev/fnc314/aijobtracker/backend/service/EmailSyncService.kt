package dev.fnc314.aijobtracker.backend.service

import com.google.cloud.Timestamp
import com.google.cloud.firestore.DocumentReference
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.SetOptions
import dev.fnc314.aijobtracker.backend.BackendBootstrap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.time.Instant

private const val MIN_COMPANY_WORD_LENGTH: Int = 3
private const val FIRESTORE_BATCH_LIMIT: Int = 450

/**
 * Handles email correlation backfill, related-email search, and manual email rectification.
 */
internal object EmailSyncService {
  private val noiseKeywords = listOf(
    "receipt", "payment", "\\border\\b", "invoice", "statement", "deposit",
    "security alert", "sign-in", "free cloud", "cookie", "talent scout digest",
    "digest", "newsletter",
  )

  private val noisePatterns = noiseKeywords.map { keyword ->
    if (keyword.startsWith("\\b")) {
      Regex("\\b${keyword.removePrefix("\\b").removeSuffix("\\b")}\\b", RegexOption.IGNORE_CASE)
    } else {
      Regex(keyword, RegexOption.IGNORE_CASE)
    }
  }

  private val jobSignalPhrases = listOf(
    "update on your job application", "your application to", "application status",
    "thank you for applying", "application received", "unfortunately",
    "not moving forward", "no longer under consideration", "not selected",
    "position has been filled", "job offer", "pleased to offer",
    "interview", "phone screen", "schedule a call", "assessment", "offer letter",
  )

  private val atsSenderDomains = listOf(
    "greenhouse.io", "greenhouse-mail.io", "lever.co", "myworkday.com", "ashbyhq.com",
    "smartrecruiters.com", "icims.com", "bamboohr.com", "workday.com", "talent.neptun.so",
  )

  private val rejectionPhrases = listOf(
    "regret",
    "not moving forward",
    "unfortunately",
    "decision to move forward with other",
    "move forward with other candidates",
    "difficult decision",
    "other candidates were more aligned",
  )

  /** Finds Firestore email message IDs matching [companyId] while excluding [excludeMessageId]. */
  internal fun findRelatedEmails(companyId: String, excludeMessageId: String): List<String> {
    val db = BackendBootstrap.remoteDatabase
    val companyWords = companyId.split("-").filter { it.length >= MIN_COMPANY_WORD_LENGTH }
    val emailsSnap = db.collection("emails").get().get()
    return emailsSnap.documents.mapNotNull { doc ->
      extractMatchingRelatedId(doc.data, companyId, excludeMessageId, companyWords)
    }.distinct()
  }

  private fun extractMatchingRelatedId(
    data: Map<String, Any?>,
    companyId: String,
    excludeMessageId: String,
    companyWords: List<String>,
  ): String? {
    val mid = (data["id"] as? String) ?: (data["messageId"] as? String) ?: return null
    if (mid == excludeMessageId) {
      return null
    }
    if ((data["companyId"] as? String) == companyId) {
      return mid
    }

    val combined = "${(data["subject"] as? String).orEmpty()} ${(data["snippet"] as? String).orEmpty()}".lowercase()
    return if (companyWords.all { combined.contains(it) }) {
      mid
    } else {
      null
    }
  }

  /** Backfills and classifies inbox messages from [inboxFile] into the Firestore `emails` collection. */
  internal fun backfillEmails(inboxFile: File?, dryRun: Boolean): Map<String, Any> {
    val file = EmailDiscoveryService.resolveInboxFile(inboxFile) ?: File("generated/email-inbox.json")
    if (!file.exists()) {
      return mapOf("status" to "ERROR", "message" to "Inbox file not found at ${file.path}", "processed" to 0)
    }

    val db = BackendBootstrap.remoteDatabase
    val messages = Json.parseToJsonElement(file.readText()).jsonObject["messages"]?.jsonArray ?: JsonArray(emptyList())
    val messageToApp = buildMessageToAppIndex(db)
    val state = BackfillState(db = db, dryRun = dryRun)

    for (msgElem in messages) {
      processBackfillMessage(msgElem.jsonObject, messageToApp, state)
    }
    if (!dryRun && state.batchSize > 0) {
      state.batch.commit().get()
    }

    return mapOf(
      "status" to "SUCCESS",
      "processed" to messages.size,
      "createdOrUpdated" to state.created,
      "noise" to state.noiseCount,
      "dryRun" to dryRun,
    )
  }

  private fun processBackfillMessage(
    msg: kotlinx.serialization.json.JsonObject,
    messageToApp: Map<String, Pair<String, String?>>,
    state: BackfillState,
  ) {
    val messageId = msg["messageId"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
    if (messageId.isEmpty()) {
      return
    }

    val subject = msg["subject"]?.jsonPrimitive?.contentOrNull ?: ""
    val sender = msg["sender"]?.jsonPrimitive?.contentOrNull ?: ""
    val snippet = msg["snippet"]?.jsonPrimitive?.contentOrNull ?: ""
    val receivedAt = msg["receivedAt"]?.jsonPrimitive?.contentOrNull
    val appCorrelation = messageToApp[messageId]
    val initialStatus = classifyInitialStatus(subject, sender, snippet, appCorrelation?.first)
    if (initialStatus == "NOISE") {
      state.noiseCount++
    }

    val docData = mutableMapOf<String, Any?>(
      "id" to messageId,
      "from" to sender,
      "subject" to subject,
      "snippet" to snippet,
      "receivedAt" to receivedAt,
      "status" to initialStatus,
      "applicationId" to (
        if (initialStatus == "NOISE") {
          null
        } else {
          appCorrelation?.first
        }
        ),
      "companyId" to (
        if (initialStatus == "NOISE") {
          null
        } else {
          appCorrelation?.second
        }
        ),
      "updatedAt" to Instant.now().toString(),
    )

    if (!state.dryRun) {
      state.batch.set(state.db.collection("emails").document(messageId), docData, SetOptions.merge())
      state.batchSize++
      if (state.batchSize >= FIRESTORE_BATCH_LIMIT) {
        state.batch.commit().get()
        state.batchSize = 0
      }
    }
    state.created++
  }

  /** Mutable batch writer and progress counters for email backfill operations. */
  private class BackfillState(
    /** Firestore client used for committing batched email writes. */
    internal val db: Firestore,
    /** When `true`, skips Firestore write commits while recording counters. */
    internal val dryRun: Boolean,
  ) {
    /** Active Firestore write batch accumulating upserts. */
    internal val batch = db.batch()

    /** Number of pending writes currently queued in [batch]. */
    internal var batchSize: Int = 0

    /** Total number of email documents created or updated. */
    internal var created: Int = 0

    /** Count of processed emails classified as `NOISE`. */
    internal var noiseCount: Int = 0
  }

  private fun buildMessageToAppIndex(db: Firestore): Map<String, Pair<String, String?>> {
    val messageToApp = mutableMapOf<String, Pair<String, String?>>()
    for (doc in db.collection("applications").get().get().documents) {
      val appId = doc.id
      val companyId = doc.getString("companyId")
      val ids = ((doc.get("emailMessageIds") as? List<*>) ?: emptyList<Any>()).map { it.toString() }
      ids.forEach { messageToApp[it] = appId to companyId }

      for (ev in doc.reference.collection("events").get().get().documents) {
        val evEmailId = ev.getString("emailMessageId")
        if (!evEmailId.isNullOrBlank()) {
          messageToApp[evEmailId] = appId to companyId
        }
      }
    }
    return messageToApp
  }

  /** Returns `true` when email metadata matches noise keywords without job or ATS sender signals. */
  internal fun isNoiseEmail(
    subject: String,
    sender: String,
    snippet: String,
    combinedLower: String,
  ): Boolean {
    val hasJobSignals = jobSignalPhrases.any { combinedLower.contains(it) } ||
      atsSenderDomains.any { sender.lowercase().contains(it) }
    return !hasJobSignals && noisePatterns.any { it.containsMatchIn("$subject $snippet") }
  }

  /** Classifies an interview email as `INTERVIEW_CONFIRMATION` or `INTERVIEW_REQUEST` from [combinedLower]. */
  internal fun classifyInterviewStatus(combinedLower: String): String =
    if (combinedLower.contains("confirmed") || combinedLower.contains("calendar")) {
      "INTERVIEW_CONFIRMATION"
    } else {
      "INTERVIEW_REQUEST"
    }

  private fun classifyInitialStatus(
    subject: String,
    sender: String,
    snippet: String,
    matchedAppId: String?,
  ): String {
    val combinedLower = "$subject $sender $snippet".lowercase()
    return when {
      isNoiseEmail(subject, sender, snippet, combinedLower) -> {
        "NOISE"
      }

      combinedLower.contains("interview") || combinedLower.contains("phone screen") -> {
        classifyInterviewStatus(combinedLower)
      }

      combinedLower.contains("offer") -> {
        "OFFER"
      }

      rejectionPhrases.any { combinedLower.contains(it) } -> {
        "REJECTION"
      }

      combinedLower.contains(
        "received your application",
      ) || combinedLower.contains("thank you for applying") -> {
        "ACKNOWLEDGEMENT"
      }

      combinedLower.contains("assessment") || combinedLower.contains("coding challenge") -> {
        "ASSESSMENT"
      }

      matchedAppId != null -> {
        "CORRESPONDENCE"
      }

      else -> {
        "UNCLASSIFIED"
      }
    }
  }

  /** Reassigns or reclassifies email [messageId] in Firestore and updates linked application message arrays. */
  internal fun rectifyEmail(
    messageId: String,
    targetApplicationId: String?,
    status: String,
    isNoise: Boolean,
    dryRun: Boolean,
  ): Map<String, Any?> {
    val db = BackendBootstrap.remoteDatabase
    val emailRef = db.collection("emails").document(messageId)
    val emailSnap = emailRef.get().get()

    val normalizedStatus = if (isNoise) {
      "NOISE"
    } else {
      status.trim().uppercase()
    }
    val effectiveAppId = if (normalizedStatus ==
      "NOISE"
    ) {
      null
    } else {
      targetApplicationId?.trim()?.takeIf { it.isNotBlank() }
    }
    val previousAppId = if (emailSnap.exists()) {
      emailSnap.getString("applicationId")
    } else {
      null
    }
    val resolvedCompanyId = resolveTargetCompanyId(db, effectiveAppId)

    val updates = mutableMapOf<String, Any?>(
      "id" to messageId,
      "status" to normalizedStatus,
      "applicationId" to effectiveAppId,
      "companyId" to resolvedCompanyId,
      "rectifiedAt" to Instant.now().toString(),
      "updatedAt" to Instant.now().toString(),
    )

    if (!dryRun) {
      executeRectifyTransaction(db, messageId, previousAppId, effectiveAppId, emailRef, updates)
    }

    return mapOf(
      "status" to "SUCCESS",
      "messageId" to messageId,
      "applicationId" to effectiveAppId,
      "previousApplicationId" to previousAppId,
      "emailStatus" to normalizedStatus,
      "companyId" to resolvedCompanyId,
      "dryRun" to dryRun,
    )
  }

  private fun resolveTargetCompanyId(db: Firestore, effectiveAppId: String?): String? {
    if (effectiveAppId.isNullOrBlank()) {
      return null
    }
    val appDoc = db.collection("applications").document(effectiveAppId).get().get()
    if (!appDoc.exists()) {
      throw IllegalArgumentException("Target application $effectiveAppId not found.")
    }
    return appDoc.getString("companyId")
  }

  private fun executeRectifyTransaction(
    db: Firestore,
    messageId: String,
    previousAppId: String?,
    effectiveAppId: String?,
    emailRef: DocumentReference,
    updates: Map<String, Any?>,
  ) {
    db.runTransaction { tx ->
      if (!previousAppId.isNullOrBlank() && previousAppId != effectiveAppId) {
        val prevRef = db.collection("applications").document(previousAppId)
        val prevSnap = tx.get(prevRef).get()
        if (prevSnap.exists()) {
          val existingIds = ((prevSnap.get("emailMessageIds") as? List<*>) ?: emptyList<Any>())
            .map { it.toString() }
            .filter { it != messageId }
          tx.update(prevRef, mapOf("emailMessageIds" to existingIds, "updatedAt" to Timestamp.now()))
        }
      }

      if (!effectiveAppId.isNullOrBlank() && effectiveAppId != previousAppId) {
        val targetRef = db.collection("applications").document(effectiveAppId)
        val targetSnap = tx.get(targetRef).get()
        if (targetSnap.exists()) {
          val existingIds = ((targetSnap.get("emailMessageIds") as? List<*>) ?: emptyList<Any>())
            .map { it.toString() }
            .toMutableSet()
          existingIds.add(messageId)
          tx.update(targetRef, mapOf("emailMessageIds" to existingIds.toList(), "updatedAt" to Timestamp.now()))
        }
      }

      tx.set(emailRef, updates, SetOptions.merge())
      null
    }.get()
  }
}
