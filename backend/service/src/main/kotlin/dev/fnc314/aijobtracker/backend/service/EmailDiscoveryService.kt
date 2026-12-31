package dev.fnc314.aijobtracker.backend.service

import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.FirestoreException
import com.google.firebase.FirebaseException
import dev.fnc314.aijobtracker.backend.BackendBootstrap
import dev.fnc314.aijobtracker.backend.BackendService.DiscoveryCandidate
import dev.fnc314.aijobtracker.records.parser.DocumentIdGenerator
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.util.concurrent.ExecutionException

private const val MIN_COMPANY_MATCH_LENGTH: Int = 2
private const val MIN_ROLE_LENGTH: Int = 2
private const val MAX_ROLE_LENGTH: Int = 100

/**
 * Discovers untracked job applications from email evidence and stages proposals.
 */
internal object EmailDiscoveryService {
  private val atsDomains = listOf(
    "greenhouse.io", "lever.co", "myworkday.com", "ashbyhq.com",
    "smartrecruiters.com", "icims.com", "bamboohr.com", "workday.com", "talent.neptun.so",
  )

  private val atsCompanyPatterns = listOf(
    Regex("update on your (?:job )?application at ([^\\s,]+)", RegexOption.IGNORE_CASE),
    Regex("your application to ([^\\s,]+)", RegexOption.IGNORE_CASE),
    Regex("application status at ([^\\s,]+)", RegexOption.IGNORE_CASE),
    Regex("from ([^\\s,]+) recruiting", RegexOption.IGNORE_CASE),
    Regex("from ([^\\s,]+) careers", RegexOption.IGNORE_CASE),
    Regex("from ([^\\s,]+) talent", RegexOption.IGNORE_CASE),
    Regex("from ([^\\s,]+) hiring", RegexOption.IGNORE_CASE),
    Regex("from ([^\\s,]+) hr", RegexOption.IGNORE_CASE),
  )

  private val subjectCompanyPatterns = listOf(
    Regex("update on your (?:job )?application at ([^\\s,]+)", RegexOption.IGNORE_CASE),
    Regex("your application to ([^\\s,]+)", RegexOption.IGNORE_CASE),
    Regex("application status at ([^\\s,]+)", RegexOption.IGNORE_CASE),
    Regex("regarding your application at ([^\\s,]+)", RegexOption.IGNORE_CASE),
    Regex("your application with ([^\\s,]+)", RegexOption.IGNORE_CASE),
  )

  private val rolePatterns = listOf(
    Regex("position[:\\s]+([^\\n,]+)", RegexOption.IGNORE_CASE),
    Regex("role[:\\s]+([^\\n,]+)", RegexOption.IGNORE_CASE),
    Regex("job title[:\\s]+([^\\n,]+)", RegexOption.IGNORE_CASE),
    Regex("for the ([^\\s,]+) (?:position|role|opening)", RegexOption.IGNORE_CASE),
    Regex("as ([^\\s,]+) (?:engineer|developer|architect|lead|manager)", RegexOption.IGNORE_CASE),
    Regex(
      "([A-Za-z]+ (?:Engineer|Developer|Architect|Lead|Manager|Director|Principal)) (?:position|role|opening)",
      RegexOption.IGNORE_CASE,
    ),
    Regex("application for ([^\\n,]+)", RegexOption.IGNORE_CASE),
    Regex("re: ([^\\n,]+) (?:application|position|role)", RegexOption.IGNORE_CASE),
  )

  /** Scans uncorrelated emails and optional [inboxFile] messages since [since] to find untracked applications. */
  internal fun discoverUntrackedApplications(inboxFile: File?, since: String?): List<DiscoveryCandidate> {
    val db = BackendBootstrap.remoteDatabase
    val trackedIndex = loadTrackedCompaniesIndex(db)
    val inboxMessages = loadInboxMessages(inboxFile)
    val labelToMessages = indexJobLabels(inboxMessages)
    val allUncorrelated = collectUncorrelatedEmails(db, labelToMessages, since)

    val companyGroups = mutableMapOf<String, MutableList<Map<String, Any?>>>()
    for (email in allUncorrelated.values) {
      val company = extractCompanyFromEmail(email, inboxMessages, labelToMessages)
      if (!company.isNullOrBlank() && !trackedIndex.namesLower.contains(company.lowercase())) {
        companyGroups.computeIfAbsent(company.lowercase()) { mutableListOf() }.add(email)
      }
    }

    return companyGroups.entries.mapNotNull { (companyLower, emails) ->
      val company = companyLower.replaceFirstChar { it.uppercase() }
      val companyId = DocumentIdGenerator.slug(company)
      if (trackedIndex.companyIds.contains(companyId)) {
        null
      } else {
        buildDiscoveryCandidate(company, companyId, emails, inboxMessages, labelToMessages, allUncorrelated)
      }
    }
  }

  private fun loadTrackedCompaniesIndex(db: Firestore): TrackedCompaniesIndex {
    val appsSnap = db.collection("applications").get().get()
    val trackedCompanyIds = mutableSetOf<String>()
    val trackedCompanies = mutableSetOf<String>()
    for (doc in appsSnap.documents) {
      val cid = doc.getString("companyId")
      if (!cid.isNullOrBlank()) {
        trackedCompanyIds.add(cid)
        doc.getString("company")?.takeIf { it.isNotBlank() }?.let { trackedCompanies.add(it.lowercase()) }
      }
    }
    return TrackedCompaniesIndex(trackedCompanyIds, trackedCompanies)
  }

  private fun indexJobLabels(inboxMessages: List<Map<String, Any?>>): Map<String, MutableList<Map<String, Any?>>> {
    val labelToMessages = mutableMapOf<String, MutableList<Map<String, Any?>>>()
    for (msg in inboxMessages) {
      val labels = (msg["labels"] as? List<*>)?.map { it.toString() } ?: emptyList()
      for (label in labels) {
        if (label.startsWith("JOB/")) {
          labelToMessages.computeIfAbsent(label) { mutableListOf() }.add(msg)
        }
      }
    }
    return labelToMessages
  }

  private fun collectUncorrelatedEmails(
    db: Firestore,
    labelToMessages: Map<String, MutableList<Map<String, Any?>>>,
    since: String?,
  ): Map<String, Map<String, Any?>> {
    val uncorrelated = mutableMapOf<String, Map<String, Any?>>()
    for (doc in db.collection("emails").get().get().documents) {
      val data = doc.data
      val appId = data["applicationId"] as? String
      val status = (data["status"] as? String) ?: "UNCLASSIFIED"
      val receivedAt = data["receivedAt"] as? String
      val matchesSince = since.isNullOrBlank() || receivedAt.isNullOrBlank() ||
        receivedAt.substringBefore("T").substringBefore("t") >= since
      if (appId.isNullOrBlank() && status != "NOISE" && matchesSince) {
        val mid = (data["id"] as? String) ?: (data["messageId"] as? String)
        if (!mid.isNullOrBlank()) {
          uncorrelated[mid] = data
        }
      }
    }

    for (messages in labelToMessages.values) {
      for (msg in messages) {
        val messageId = msg["messageId"] as? String
        if (!messageId.isNullOrBlank()) {
          val emailData = db.collection("emails").document(messageId).get().get().data
          if (emailData != null && (emailData["applicationId"] as? String).isNullOrBlank()) {
            uncorrelated[messageId] = emailData
          }
        }
      }
    }
    return uncorrelated
  }

  private fun buildDiscoveryCandidate(
    company: String,
    companyId: String,
    emails: List<Map<String, Any?>>,
    inboxMessages: List<Map<String, Any?>>,
    labelToMessages: Map<String, MutableList<Map<String, Any?>>>,
    allUncorrelated: Map<String, Map<String, Any?>>,
  ): DiscoveryCandidate {
    val primaryEmail = emails.first()
    val messageId = (primaryEmail["id"] as? String) ?: (primaryEmail["messageId"] as? String) ?: ""
    val sourceLabel = extractSourceLabel(primaryEmail, labelToMessages)
    return DiscoveryCandidate(
      company = company,
      companyId = companyId,
      role = extractRoleFromEmails(emails, inboxMessages),
      status = inferStatusFromEmails(emails),
      messageId = messageId,
      subject = primaryEmail["subject"] as? String ?: "",
      sender = primaryEmail["from"] as? String ?: "",
      receivedAt = primaryEmail["receivedAt"] as? String,
      confidence = if (sourceLabel != null) {
        "HIGH_CONFIDENCE"
      } else {
        "MEDIUM_CONFIDENCE"
      },
      relatedMessageIds = EmailSyncService.findRelatedEmails(companyId, messageId),
      sourceLabel = sourceLabel,
    )
  }

  /** Resolves an existing email inbox JSON dump from [inboxFile] or standard generated fallback paths. */
  internal fun resolveInboxFile(inboxFile: File?): File? = listOfNotNull(
    inboxFile,
    File("generated/email-inbox.json"),
    File("generated/gmail-inbox.json"),
    File("../generated/email-inbox.json"),
    File("../generated/gmail-inbox.json"),
    File("../../generated/email-inbox.json"),
    File("../../generated/gmail-inbox.json"),
  ).firstOrNull { it.exists() }

  private fun loadInboxMessages(inboxFile: File?): List<Map<String, Any?>> {
    val file = resolveInboxFile(inboxFile) ?: return emptyList()
    return try {
      val parsed = Json.parseToJsonElement(file.readText()).jsonObject
      val messages = parsed["messages"]?.jsonArray ?: JsonArray(emptyList())
      messages.mapNotNull { msgElem ->
        val msg = msgElem.jsonObject
        val mid = msg["messageId"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
        mapOf<String, Any?>(
          "messageId" to mid,
          "subject" to (msg["subject"]?.jsonPrimitive?.contentOrNull ?: ""),
          "sender" to (msg["sender"]?.jsonPrimitive?.contentOrNull ?: ""),
          "snippet" to (msg["snippet"]?.jsonPrimitive?.contentOrNull ?: ""),
          "receivedAt" to msg["receivedAt"]?.jsonPrimitive?.contentOrNull,
          "labels" to (msg["labels"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList()),
          "body" to (msg["body"]?.jsonPrimitive?.contentOrNull ?: ""),
        )
      }
    } catch (_: IOException) {
      emptyList()
    } catch (_: SerializationException) {
      emptyList()
    } catch (_: IllegalStateException) {
      emptyList()
    } catch (_: IllegalArgumentException) {
      emptyList()
    }
  }

  private fun extractCompanyFromEmail(
    email: Map<String, Any?>,
    inboxMessages: List<Map<String, Any?>>,
    labelToMessages: Map<String, MutableList<Map<String, Any?>>>,
  ): String? {
    val messageId = (email["id"] as? String) ?: (email["messageId"] as? String) ?: ""
    val subject = (email["subject"] as? String) ?: ""
    val sender = (email["from"] as? String) ?: ""
    val snippet = (email["snippet"] as? String) ?: ""

    return extractCompanyFromLabels(messageId, inboxMessages, labelToMessages)
      ?: extractCompanyFromSender(sender, subject, snippet)
      ?: findCompanyPatternMatch(subjectCompanyPatterns, "$subject $snippet")
  }

  private fun extractCompanyFromLabels(
    messageId: String,
    inboxMessages: List<Map<String, Any?>>,
    labelToMessages: Map<String, MutableList<Map<String, Any?>>>,
  ): String? {
    val labelFromMap = labelToMessages.entries
      .firstOrNull { (label, msgs) ->
        label.startsWith(
          "JOB/",
        ) && msgs.any { (it["messageId"] as? String) == messageId }
      }
      ?.key?.substringAfter("/")
    if (labelFromMap != null) {
      return labelFromMap
    }

    val msg = inboxMessages.firstOrNull { (it["messageId"] as? String) == messageId } ?: return null
    val labels = (msg["labels"] as? List<*>)?.map { it.toString() }.orEmpty()
    return labels.firstOrNull { it.startsWith("JOB/") }?.substringAfter("/")
  }

  private fun extractCompanyFromSender(
    sender: String,
    subject: String,
    snippet: String,
  ): String? {
    if (sender.contains(
        "myworkday.com",
        ignoreCase = true,
      ) || sender.contains("myworkdayjobs.com", ignoreCase = true)
    ) {
      val userPart = sender.substringBefore("@").trim().trim('"', '\'')
      if (userPart.isNotBlank() && !userPart.equals(
          "noreply",
          ignoreCase = true,
        ) && !userPart.equals("no-reply", ignoreCase = true)
      ) {
        return userPart
      }
    }
    if (atsDomains.any { sender.contains(it, ignoreCase = true) }) {
      return findCompanyPatternMatch(atsCompanyPatterns, "$subject $snippet")
    }
    return null
  }

  private fun findCompanyPatternMatch(patterns: List<Regex>, text: String): String? =
    patterns.firstNotNullOfOrNull { pattern ->
      pattern.find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.length > MIN_COMPANY_MATCH_LENGTH }
    }

  private fun extractRoleFromEmails(emails: List<Map<String, Any?>>, inboxMessages: List<Map<String, Any?>>): String {
    val bodyByMessageId = inboxMessages.mapNotNull { msg ->
      val mid = msg["messageId"] as? String
      val body = msg["body"] as? String
      if (mid != null && !body.isNullOrBlank()) {
        mid to body
      } else {
        null
      }
    }.toMap()

    for (email in emails) {
      val messageId = (email["id"] as? String) ?: (email["messageId"] as? String) ?: ""
      val bodyRole = bodyByMessageId[messageId]?.let(::findRoleMatch)
      if (bodyRole != null) {
        return bodyRole
      }

      val combined = "${(email["subject"] as? String).orEmpty()} ${(email["snippet"] as? String).orEmpty()}"
      val headerRole = findRoleMatch(combined)
      if (headerRole != null) {
        return headerRole
      }
    }
    return "Unknown / To Be Confirmed"
  }

  private fun findRoleMatch(text: String): String? = rolePatterns.firstNotNullOfOrNull { pattern ->
    pattern.find(text)?.groupValues?.getOrNull(1)?.trim()
      ?.takeIf { it.length in (MIN_ROLE_LENGTH + 1) until MAX_ROLE_LENGTH }
  }

  private fun inferStatusFromEmails(emails: List<Map<String, Any?>>): String {
    val rejectionKeywords = listOf(
      "unfortunately", "not moving forward", "regret", "no longer under consideration",
      "not selected", "won't be moving forward", "will not be moving forward",
      "decided to move forward with other", "decision to move forward with other",
      "move forward with other candidates", "difficult decision",
      "other candidates were more aligned", "position has been filled", "position was filled",
    )
    val offerKeywords = listOf("job offer", "pleased to offer", "offer letter", "we would like to offer")
    val interviewKeywords = listOf("interview", "phone screen", "schedule a call", "schedule a chat")
    val acknowledgementKeywords = listOf("thank you for applying", "application received", "we have received")

    for (email in emails) {
      val combined = "${(email["subject"] as? String).orEmpty()} ${(email["snippet"] as? String).orEmpty()}".lowercase()
      val matchedStatus = when {
        rejectionKeywords.any { combined.contains(it) } -> "REJECTED"
        offerKeywords.any { combined.contains(it) } -> "OFFER"
        interviewKeywords.any { combined.contains(it) } -> "INTERVIEWING"
        acknowledgementKeywords.any { combined.contains(it) } -> "SUBMITTED"
        else -> null
      }
      if (matchedStatus != null) {
        return matchedStatus
      }
    }
    return "SUBMITTED"
  }

  private fun extractSourceLabel(
    email: Map<String, Any?>,
    labelToMessages: Map<String, MutableList<Map<String, Any?>>>,
  ): String? {
    val messageId = (email["id"] as? String) ?: (email["messageId"] as? String) ?: ""
    return labelToMessages.entries
      .firstOrNull { (label, messages) ->
        label.startsWith(
          "JOB/",
        ) && messages.any { (it["messageId"] as? String) == messageId }
      }
      ?.key
  }

  /** Stages a `DISCOVER` pending proposal in Firestore for [candidates] unless [dryRun] is `true`. */
  internal fun stageDiscoveryProposals(candidates: List<DiscoveryCandidate>, dryRun: Boolean): Map<String, Any> {
    if (candidates.isEmpty()) {
      return mapOf(
        "status" to "SUCCESS",
        "proposalsStaged" to 0,
        "message" to "No discovery candidates found",
      )
    }

    val changes = candidates.map(::buildProposalChange)
    val proposalId = UUID.randomUUID().toString()
    val timestamp = Instant.now().toString()
    val proposal = mapOf(
      "proposalId" to proposalId,
      "createdAt" to timestamp,
      "dueAt" to Instant.now().plus(1, ChronoUnit.DAYS).toString(),
      "collectedAt" to timestamp,
      "kind" to "DISCOVER",
      "state" to "PENDING",
      "trigger" to "DISCOVERY",
      "scope" to mapOf("applicationIds" to emptyList<String>(), "lookbackFrom" to null, "query" to null),
      "changes" to changes,
      "unmatched" to emptyList<Any>(),
    )

    if (!dryRun) {
      BackendBootstrap.remoteDatabase.collection("pending-proposals").document(proposalId).set(proposal)
      dispatchProposalNotificationSafely(proposalId, changes.size)
    }

    return mapOf(
      "status" to "SUCCESS",
      "proposalsStaged" to 1,
      "proposalId" to proposalId,
      "candidates" to candidates.size,
      "dryRun" to dryRun,
    )
  }

  private fun buildProposalChange(candidate: DiscoveryCandidate): Map<String, Any?> = mapOf(
    "applicationId" to null,
    "eventType" to "DISCOVER",
    "statusFrom" to null,
    "statusTo" to candidate.status,
    "confidence" to candidate.confidence,
    "discoveredCompany" to candidate.company,
    "discoveredCompanyId" to candidate.companyId,
    "discoveredRole" to candidate.role,
    "sourceEmail" to mapOf(
      "messageId" to candidate.messageId,
      "subject" to candidate.subject,
      "sender" to candidate.sender,
      "receivedAt" to candidate.receivedAt,
    ),
    "relatedEmails" to candidate.relatedMessageIds,
    "sourceLabel" to candidate.sourceLabel,
  )

  private fun dispatchProposalNotificationSafely(proposalId: String, stagedChangesCount: Int) {
    try {
      NotificationDispatchService.notifyNewProposal(
        proposalId = proposalId,
        stagedChangesCount = stagedChangesCount,
      )
    } catch (e: FirestoreException) {
      println("Notice: FCM dispatch skipped or failed: ${e.message}")
    } catch (e: FirebaseException) {
      println("Notice: FCM dispatch skipped or failed: ${e.message}")
    } catch (e: ExecutionException) {
      println("Notice: FCM dispatch skipped or failed: ${e.message}")
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      println("Notice: FCM dispatch skipped or failed: ${e.message}")
    } catch (e: IllegalArgumentException) {
      println("Notice: FCM dispatch skipped or failed: ${e.message}")
    } catch (e: IllegalStateException) {
      println("Notice: FCM dispatch skipped or failed: ${e.message}")
    }
  }

  /** Lookup index of company slugs and lowercased names already tracked in applications. */
  private data class TrackedCompaniesIndex(
    /** Canonical company slugs already referenced by tracked applications. */
    internal val companyIds: Set<String>,
    /** Lowercased company display names already referenced by tracked applications. */
    internal val namesLower: Set<String>,
  )
}
