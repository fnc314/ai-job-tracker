package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.subcommands
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.multiple
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.gray
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.firestore.FieldValue
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.FirestoreException
import com.google.cloud.firestore.SetOptions
import dev.fnc314.aijobtracker.backend.BackendService
import dev.fnc314.aijobtracker.backend.classification.EmailClassifier
import dev.fnc314.aijobtracker.backend.classification.SourceEmail
import dev.fnc314.aijobtracker.backend.classification.StagedEmailChange
import dev.fnc314.aijobtracker.backend.classification.UnmatchedEmail
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ExecutionException

/**
 * CLI command group for email ingestion, inbox reading, label syncing, and proposal staging.
 */
public class EmailCommand : CliktCommand(name = "email") {
  init {
    subcommands(
      EmailSyncLabelsCommand(),
      EmailReadInboxCommand(),
      EmailCollectCommand(),
      EmailDiscoverCommand(),
    )
  }

  override fun run(): Unit = Unit
}

/**
 * CLI subcommand that fetches mail provider labels and caches job-related label metadata.
 */
internal class EmailSyncLabelsCommand : CliktCommand(name = "sync-labels") {
  private val verbose: Boolean by option("-v", "--verbose", help = "Print detailed progress").flag(default = false)
  private val labels: List<String> by option(
    "--label",
    help = "Fetch only these label(s)/folder(s) (repeatable or comma-separated)",
  ).multiple()
  private val since: String? by option("--since", help = "Lookback start date, YYYY-MM-DD")
  private val timeout: String? by option("--timeout", help = "Timeout in seconds")

  override fun run() {
    val t = Terminal()
    t.println(cyan("Syncing email labels via mail provider..."))
    val composioBin = findComposioBin() ?: run {
      t.println(red("Error: composio binary not found in PATH (~/.local/bin/composio)"))
      return
    }

    try {
      val output = runComposioListLabels(composioBin, t) ?: return
      val labelsJson = extractJsonFromOutput(output)
      val generatedDir = getGeneratedDir()
      File(generatedDir, "gmail-labels.json").writeText(labelsJson)

      val rawLabels = extractLabelsArray(Json.parseToJsonElement(labelsJson))
      val jobLabels = rawLabels.filter { elem ->
        val name = elem.jsonObject["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
        name.equals("JOB", ignoreCase = true) || name.startsWith("JOB/", ignoreCase = true)
      }
      File(generatedDir, "gmail-job-labels.json").writeText(Json.encodeToString(JsonArray(jobLabels)))

      updateSyncLabelMetadata(jobLabels, t)
      t.println(green("✓ Successfully synced ${rawLabels.size} labels (${jobLabels.size} JOB labels cached)"))
    } catch (e: IOException) {
      t.println(red("Error executing sync-labels: ${e.message}"))
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      t.println(red("Interrupted executing sync-labels: ${e.message}"))
    } catch (e: SerializationException) {
      t.println(red("Error parsing sync-labels response: ${e.message}"))
    } catch (e: IllegalArgumentException) {
      t.println(red("Error executing sync-labels: ${e.message}"))
    }
  }

  private fun runComposioListLabels(composioBin: String, t: Terminal): String? {
    val process = ProcessBuilder(composioBin, "execute", "GMAIL_LIST_LABELS", "-d", "{}")
      .redirectErrorStream(true)
      .start()
    val output = process.inputStream.bufferedReader().use { it.readText() }
    val exitCode = process.waitFor()
    if (exitCode != 0) {
      t.println(yellow("Provider list labels output: $output"))
      t.println(red("Failed to list labels (exit code $exitCode)"))
      return null
    }
    return output
  }

  private fun extractLabelsArray(parsed: JsonElement): JsonArray = when (parsed) {
    is JsonObject -> parsed["labels"]?.jsonArray ?: parsed["data"]?.jsonObject?.get("labels")?.jsonArray
    is JsonArray -> parsed
    else -> null
  } ?: JsonArray(emptyList())

  private fun updateSyncLabelMetadata(jobLabels: List<JsonElement>, t: Terminal) {
    try {
      val db = RemoteDataSourceProvider.remote
      val labelNames = jobLabels.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }
      db.collection("meta").document("sync").set(
        mapOf(
          "gmail" to mapOf(
            "labels" to labelNames,
            "labelsSeenAt" to Instant.now().toString(),
          ),
        ),
        SetOptions.merge(),
      ).get()
    } catch (e: ExecutionException) {
      t.println(yellow("Warning: could not update Firestore meta/sync: ${e.message}"))
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      t.println(yellow("Warning: interrupted updating Firestore meta/sync: ${e.message}"))
    } catch (e: FirestoreException) {
      t.println(yellow("Warning: could not update Firestore meta/sync: ${e.message}"))
    } catch (e: IllegalStateException) {
      t.println(yellow("Warning: could not update Firestore meta/sync: ${e.message}"))
    }
  }
}

/**
 * CLI subcommand that fetches matching job emails from the inbox and writes them to local cache.
 */
internal class EmailReadInboxCommand : CliktCommand(name = "read-inbox") {
  private val verbose: Boolean by option("-v", "--verbose", help = "Print detailed progress").flag(default = false)
  private val labels: List<String> by option(
    "--label",
    help = "Fetch only these label(s)/folder(s) (repeatable or comma-separated)",
  ).multiple()
  private val since: String? by option("--since", help = "Lookback start date, YYYY-MM-DD")
  private val max: String? by option("--max", help = "Total messages to collect")
  private val timeout: String? by option("--timeout", help = "Timeout in seconds")
  private val dryRun: Boolean by option(
    "--dry-run",
    help = "Read email and compare labels, but write nothing",
  ).flag(default = false)

  override fun run() {
    val t = Terminal()
    t.println(cyan("Reading job emails from inbox..."))
    val composioBin = findComposioBin() ?: run {
      t.println(red("Error: composio binary not found in PATH"))
      return
    }

    val generatedDir = getGeneratedDir()
    val fullQuery = buildSearchQuery(generatedDir, t)
    if (verbose) {
      t.println("Executing query: $fullQuery")
    }

    val effectiveLabels = effectiveLabels()
    val maxResults = max?.toIntOrNull()
      ?: if (effectiveLabels.isNotEmpty()) {
        DEFAULT_MAX_RESULTS
      } else {
        DEFAULT_MAX_RESULTS *
          WHOLE_INBOX_MAX_MULTIPLIER
      }
    val requestBody = buildFetchRequestBody(fullQuery, maxResults)
    fetchAndStoreInbox(composioBin, requestBody, maxResults, fullQuery, generatedDir, t)
  }

  private fun effectiveLabels(): List<String> =
    labels.flatMap { it.split(",") }.map(String::trim).filter(String::isNotEmpty)

  private fun buildSearchQuery(generatedDir: File, t: Terminal): String {
    val effectiveLabels = effectiveLabels()
    val exclusionQuery = " -(from:amazon to:fnc314+1@gmail.com)"
    val sinceQuery = if (!since.isNullOrBlank()) {
      " after:$since"
    } else {
      ""
    }
    if (effectiveLabels.isNotEmpty()) {
      val labelQuery = effectiveLabels.joinToString(" OR ") { "label:\"$it\"" }
      return "($labelQuery)$exclusionQuery$sinceQuery"
    }
    val jobLabelsFile = File(generatedDir, "gmail-job-labels.json")
    val labelQuery = if (jobLabelsFile.exists()) {
      readLabelQueryFromCache(jobLabelsFile, t)
    } else {
      "label:JOB"
    }
    val recipientQuery = "(to:fnc314@fnc314.com OR to:fnc314@fnc314.dev OR to:fnc314@gmail.com)"
    return "($labelQuery OR $recipientQuery)$exclusionQuery$sinceQuery"
  }

  private fun readLabelQueryFromCache(jobLabelsFile: File, t: Terminal): String = try {
    val parsed = Json.parseToJsonElement(jobLabelsFile.readText()).jsonArray
    val names = parsed.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }
    if (names.isNotEmpty()) {
      names.joinToString(" OR ") { "label:\"$it\"" }
    } else {
      "label:JOB"
    }
  } catch (e: IOException) {
    t.println(yellow("Warning: could not read cached labels (${e.message}); falling back to label:JOB"))
    "label:JOB"
  } catch (e: SerializationException) {
    t.println(yellow("Warning: could not parse cached labels (${e.message}); falling back to label:JOB"))
    "label:JOB"
  } catch (e: IllegalArgumentException) {
    t.println(yellow("Warning: invalid cached labels format (${e.message}); falling back to label:JOB"))
    "label:JOB"
  }

  private fun buildFetchRequestBody(fullQuery: String, maxResults: Int): JsonObject = JsonObject(
    mapOf(
      "user_id" to JsonPrimitive("me"),
      "query" to JsonPrimitive(fullQuery),
      "max_results" to JsonPrimitive(maxResults),
      "verbose" to JsonPrimitive(true),
      "include_payload" to JsonPrimitive(true),
    ),
  )

  private fun fetchAndStoreInbox(
    composioBin: String,
    requestBody: JsonObject,
    maxResults: Int,
    fullQuery: String,
    generatedDir: File,
    t: Terminal,
  ) {
    try {
      val rawMessages = ComposioEmailPagination.fetchMessages(requestBody, maxResults) { pageRequest ->
        val args = listOf(composioBin, "execute", "GMAIL_FETCH_EMAILS", "-d", Json.encodeToString(pageRequest))
        val process = ProcessBuilder(args).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        val exitCode = process.waitFor()
        if (exitCode != 0) {
          t.println(yellow("Provider fetch messages output: $output"))
          throw IllegalStateException("Failed to read inbox (exit code $exitCode)")
        }
        Json.parseToJsonElement(extractJsonFromOutput(output))
      }
      val normalizedMessages = rawMessages.mapNotNull(::normalizeMessageElement)
      val payload = JsonObject(
        mapOf(
          "lookbackFrom" to JsonPrimitive(since ?: ""),
          "query" to JsonPrimitive(fullQuery),
          "messages" to JsonArray(normalizedMessages),
        ),
      )

      if (dryRun) {
        t.println(green("✓ [dry-run] Found ${normalizedMessages.size} messages"))
      } else {
        File(generatedDir, "gmail-inbox.json").writeText(Json.encodeToString(payload))
        t.println(
          green("✓ Successfully fetched ${normalizedMessages.size} messages to generated/gmail-inbox.json"),
        )
      }
    } catch (e: IOException) {
      t.println(red("Error reading inbox: ${e.message}"))
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      t.println(red("Interrupted reading inbox: ${e.message}"))
    } catch (e: SerializationException) {
      t.println(red("Error parsing inbox JSON: ${e.message}"))
    } catch (e: IllegalArgumentException) {
      t.println(red("Error reading inbox: ${e.message}"))
    } catch (e: IllegalStateException) {
      t.println(red("Error reading inbox: ${e.message}"))
    }
  }

  private fun normalizeMessageElement(elem: JsonElement): JsonObject? {
    val obj = elem.jsonObject
    val id = obj["messageId"]?.jsonPrimitive?.contentOrNull
      ?: obj["id"]?.jsonPrimitive?.contentOrNull
      ?: return null
    val subj = obj["subject"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val sender = obj["sender"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val rawBody = obj["messageText"]?.jsonPrimitive?.contentOrNull
      ?: obj["body"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val cleanBody = stripHtml(rawBody)
    val snippet = if (cleanBody.isNotBlank()) {
      "$subj\n\n$cleanBody".take(SNIPPET_MAX_CHARS)
    } else {
      subj.take(SNIPPET_MAX_CHARS)
    }
    val received = obj["messageTimestamp"]?.jsonPrimitive?.contentOrNull
      ?: obj["receivedAt"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val labels = obj["labels"]?.jsonArray ?: obj["labelIds"]?.jsonArray ?: JsonArray(emptyList())

    return JsonObject(
      mapOf(
        "messageId" to JsonPrimitive(id),
        "subject" to JsonPrimitive(subj),
        "sender" to JsonPrimitive(sender),
        "snippet" to JsonPrimitive(snippet),
        "receivedAt" to JsonPrimitive(received),
        "labels" to labels,
        "body" to JsonPrimitive(cleanBody),
      ),
    )
  }

  private fun stripHtml(raw: String): String {
    if (raw.isBlank()) {
      return ""
    }
    val withoutStyles = raw.replace(STYLE_REGEX, "")
      .replace(SCRIPT_REGEX, "")
    val textOnly = withoutStyles.replace(TAG_REGEX, " ")
    return textOnly.replace("&nbsp;", " ")
      .replace("&amp;", "&")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&quot;", "\"")
      .replace(WHITESPACE_REGEX, " ")
      .trim()
  }

  private companion object {
    private const val DEFAULT_MAX_RESULTS = 50
    private const val WHOLE_INBOX_MAX_MULTIPLIER = 3
    private const val SNIPPET_MAX_CHARS = 800
    private val STYLE_REGEX = Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE)
    private val SCRIPT_REGEX = Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE)
    private val TAG_REGEX = Regex("<[^>]+>")
    private val WHITESPACE_REGEX = Regex("\\s+")
  }
}

private const val PREVIEW_MAX = 60

/**
 * CLI subcommand that classifies unread cached emails and stages review proposals.
 */
internal class EmailCollectCommand : CliktCommand(name = "collect") {
  private val jsonPath: String? by option("--json", help = "Inbox payload path")
  private val labelsPath: String? by option("--labels", help = "JSON inventory of email provider labels")
  private val trigger: String? by option("--trigger", help = "Trigger source")
  private val dryRun: Boolean by option("--dry-run", help = "Preview without writing").flag(default = false)

  override fun run() {
    val t = Terminal()
    t.println(cyan("Collecting and staging email proposals..."))
    if (!dryRun) {
      RemoteDataSourceProvider.assertWritesAllowed("email proposal collection")
    }

    val file = if (jsonPath != null) {
      File(jsonPath)
    } else {
      File(getGeneratedDir(), "gmail-inbox.json")
    }
    if (!file.exists()) {
      t.println(yellow("Inbox payload file not found: ${file.absolutePath}"))
      t.println("Run 'mise email:read-inbox' first.")
      return
    }

    val db = RemoteDataSourceProvider.remote
    val processedIds = loadProcessedMessageIds(db)
    val messagesArray = extractMessagesArray(Json.parseToJsonElement(file.readText()))
    val newMessages = filterUnprocessedMessages(messagesArray, processedIds, t)
    if (newMessages.isEmpty()) {
      t.println(green("No new messages to process."))
      return
    }

    val applications = loadApplicationsMap(db)
    val (changes, unmatched) = classifyMessages(newMessages, applications)
    t.println("Classified: ${changes.size} staged change(s), ${unmatched.size} unmatched message(s)")
    printPreview(t, changes, unmatched)

    if (dryRun) {
      t.println(green("✓ [dry-run] Proposal preview complete."))
      return
    }

    persistStagedProposal(db, newMessages, changes, unmatched, t)
  }

  private fun printPreview(
    t: Terminal,
    changes: List<StagedEmailChange>,
    unmatched: List<UnmatchedEmail>,
  ) {
    for (c in changes) {
      val who = c.applicationId ?: "lead:${c.leadCompany.orEmpty()}"
      val email = c.sourceEmail
      t.println(
        "  ${cyan("+")} $who: ${c.statusFrom ?: "-"} → ${green(c.statusTo ?: "(no change)")} " +
          "${gray("[${c.eventType}]")} " +
          gray(
            "\"${email.subject.orEmpty().take(PREVIEW_MAX)}\" from ${email.sender.orEmpty().take(PREVIEW_MAX)} " +
              "on ${email.receivedAt.orEmpty()}",
          ),
      )
    }
    for (u in unmatched) {
      t.println(
        "  ${yellow("?")} ${u.sender.orEmpty().take(PREVIEW_MAX)} — \"${u.subject.orEmpty().take(PREVIEW_MAX)}\" " +
          gray(u.receivedAt.orEmpty()),
      )
    }
  }

  private fun loadProcessedMessageIds(db: Firestore): Set<String> {
    val syncSnap = db.collection("meta").document("sync").get().get()
    val syncData = syncSnap.data ?: emptyMap<String, Any>()
    val gmailMeta = syncData["gmail"] as? Map<*, *> ?: emptyMap<String, Any>()
    return (gmailMeta["processedMessageIds"] as? List<*>)
      ?.mapNotNull { it?.toString() }
      ?.toSet()
      ?: emptySet()
  }

  private fun extractMessagesArray(parsed: JsonElement): JsonArray = when (parsed) {
    is JsonObject -> parsed["messages"]?.jsonArray
    is JsonArray -> parsed
    else -> null
  } ?: JsonArray(emptyList())

  private fun filterUnprocessedMessages(
    messagesArray: JsonArray,
    processedIds: Set<String>,
    t: Terminal,
  ): List<Map<String, Any?>> {
    val newMessages = mutableListOf<Map<String, Any?>>()
    var alreadyProcessed = 0
    for (elem in messagesArray) {
      val obj = elem.jsonObject
      val msgId = obj["id"]?.jsonPrimitive?.contentOrNull
        ?: obj["messageId"]?.jsonPrimitive?.contentOrNull
        ?: ""
      if (msgId in processedIds) {
        alreadyProcessed++
      } else {
        val flatMsg = jsonObjectToFlatMap(obj)
        if (!isExcludedAmazonAliasEmail(flatMsg)) {
          newMessages.add(flatMsg)
        }
      }
    }
    t.println(
      "Found ${messagesArray.size} total message(s) ($alreadyProcessed already processed, ${newMessages.size} new)",
    )
    return newMessages
  }

  private fun isExcludedAmazonAliasEmail(msg: Map<String, Any?>): Boolean {
    val sender = (msg["sender"] as? String) ?: (msg["from"] as? String) ?: ""
    val recipient = (msg["to"] as? String)
      ?: (msg["recipient"] as? String)
      ?: (msg["deliveredTo"] as? String)
      ?: ""
    return sender.contains("amazon", ignoreCase = true) &&
      recipient.contains("fnc314+1@gmail.com", ignoreCase = true)
  }

  private fun jsonObjectToFlatMap(obj: JsonObject): Map<String, Any?> = obj.mapValues { (_, v) ->
    when (v) {
      is JsonPrimitive -> v.contentOrNull
      is JsonArray -> v.mapNotNull { it.jsonPrimitive.contentOrNull }
      else -> v.toString()
    }
  }

  private fun loadApplicationsMap(db: Firestore): Map<String, Map<String, Any?>> =
    db.collection("applications").get().get().documents.associate { doc ->
      doc.id to doc.data
    }

  private fun classifyMessages(
    newMessages: List<Map<String, Any?>>,
    applications: Map<String, Map<String, Any?>>,
  ): Pair<List<StagedEmailChange>, List<UnmatchedEmail>> {
    val changes = mutableListOf<StagedEmailChange>()
    val unmatched = mutableListOf<UnmatchedEmail>()
    for (msg in newMessages) {
      classifySingleMessage(msg, applications, changes, unmatched)
    }
    return changes to unmatched
  }

  private fun classifySingleMessage(
    msg: Map<String, Any?>,
    applications: Map<String, Map<String, Any?>>,
    changes: MutableList<StagedEmailChange>,
    unmatched: MutableList<UnmatchedEmail>,
  ) {
    val msgId = msg["id"]?.toString() ?: msg["messageId"]?.toString() ?: ""
    val sender = msg["sender"]?.toString() ?: msg["from"]?.toString()
    val subject = msg["subject"]?.toString()
    val snippet = msg["snippet"]?.toString()
    val receivedAt = msg["receivedAt"]?.toString()
    if (VERIFICATION_NOISE_REGEX.containsMatchIn("${subject.orEmpty()} ${snippet.orEmpty()}")) {
      return
    }

    val sourceEmail = SourceEmail(
      messageId = msgId,
      subject = subject,
      sender = sender,
      receivedAt = receivedAt,
      snippet = snippet,
    )
    val matchResult = EmailClassifier.match(msg, applications)
    val appId = matchResult.applicationId
    if (appId != null) {
      val currentStatus = applications[appId]?.get("status")?.toString() ?: "UNKNOWN"
      val classified = EmailClassifier.classify(subject, msg["body"]?.toString() ?: snippet)
      changes.add(
        StagedEmailChange(
          applicationId = appId,
          eventType = classified?.eventType ?: "RECEIVED",
          statusFrom = currentStatus,
          statusTo = classified?.statusTo,
          confidence = classified?.confidence ?: "LOW_CONFIDENCE",
          sourceEmail = sourceEmail,
        ),
      )
      return
    }

    val leadCompany = EmailClassifier.extractCompany(msg)
    if (leadCompany != null) {
      changes.add(
        StagedEmailChange(
          applicationId = null,
          eventType = "LEAD",
          statusFrom = null,
          statusTo = "CONSIDERING",
          confidence = "MEDIUM_CONFIDENCE",
          sourceEmail = sourceEmail,
          leadCompany = leadCompany,
          leadChannel = "EMAIL",
        ),
      )
    } else {
      unmatched.add(
        UnmatchedEmail(
          sender = sender,
          subject = subject,
          receivedAt = receivedAt,
          reason = matchResult.reason ?: "Unmatched company and non-lead",
          snippet = snippet,
        ),
      )
    }
  }

  private fun persistStagedProposal(
    db: Firestore,
    newMessages: List<Map<String, Any?>>,
    changes: List<StagedEmailChange>,
    unmatched: List<UnmatchedEmail>,
    t: Terminal,
  ) {
    val proposalId = UUID.randomUUID().toString()
    val nowIso = Instant.now().toString()
    val proposalDoc = mapOf(
      "proposalId" to proposalId,
      "state" to "PENDING",
      "trigger" to (trigger ?: "manual"),
      "createdAt" to nowIso,
      "collectedAt" to nowIso,
      "changes" to changes.map(::serializeChange),
      "unmatched" to unmatched.map(::serializeUnmatched),
    )
    db.collection("pending-proposals").document(proposalId).set(proposalDoc).get()

    val newIds = newMessages.mapNotNull { it["id"]?.toString() ?: it["messageId"]?.toString() }
    db.collection("meta").document("sync").set(
      mapOf(
        "gmail" to mapOf(
          "processedMessageIds" to FieldValue.arrayUnion(*newIds.toTypedArray()),
          "lastCollectedAt" to nowIso,
        ),
      ),
      SetOptions.merge(),
    ).get()
    t.println(green("✓ Staged proposal $proposalId (${changes.size} changes, ${unmatched.size} unmatched)"))
  }

  private fun serializeChange(change: StagedEmailChange): Map<String, Any?> = mapOf(
    "applicationId" to change.applicationId,
    "eventType" to change.eventType,
    "statusFrom" to change.statusFrom,
    "statusTo" to change.statusTo,
    "confidence" to change.confidence,
    "leadCompany" to change.leadCompany,
    "leadChannel" to change.leadChannel,
    "sourceEmail" to mapOf(
      "messageId" to change.sourceEmail.messageId,
      "subject" to change.sourceEmail.subject,
      "sender" to change.sourceEmail.sender,
      "receivedAt" to change.sourceEmail.receivedAt,
      "snippet" to change.sourceEmail.snippet,
    ),
  )

  private fun serializeUnmatched(item: UnmatchedEmail): Map<String, Any?> = mapOf(
    "sender" to item.sender,
    "subject" to item.subject,
    "receivedAt" to item.receivedAt,
    "reason" to item.reason,
    "snippet" to item.snippet,
  )

  private companion object {
    private val VERIFICATION_NOISE_REGEX = Regex(
      "(?i)(?:verification\\s+code|confirm\\s+your\\s+identity|one-time\\s+passcode|\\botp\\b|security\\s+code|password\\s+reset)",
    )
  }
}

/**
 * CLI subcommand that scans cached emails to discover and stage untracked application leads.
 */
internal class EmailDiscoverCommand : CliktCommand(name = "discover") {
  private val all: Boolean by option("--all", help = "Scan all cached emails").flag(default = false)
  private val since: String? by option("--since", help = "Only scan emails since this date (YYYY-MM-DD)")
  private val dryRun: Boolean by option("--dry-run", help = "Preview without writing").flag(default = false)

  override fun run() {
    val t = Terminal()
    t.println(cyan("Scanning cached emails for untracked applications (discovery)..."))

    if (!dryRun) {
      RemoteDataSourceProvider.assertWritesAllowed("email discovery staging")
    }

    val candidates = BackendService.discoverUntrackedApplications(
      inboxFile = File(getGeneratedDir(), "gmail-inbox.json").takeIf { it.exists() },
      since = since,
    )

    t.println("Found ${candidates.size} untracked discovery candidate(s)")

    if (dryRun) {
      candidates.forEach { c ->
        t.println("  • Discovered: ${c.company} (${c.role})")
      }
      t.println(green("✓ [dry-run] Discovery complete."))
      return
    }

    if (candidates.isNotEmpty()) {
      val result = BackendService.stageDiscoveryProposals(candidates)
      t.println(green("✓ Successfully staged discovery proposals: $result"))
    } else {
      t.println(green("No untracked applications discovered."))
    }
  }
}

private fun findProjectRoot(): File {
  var dir = File(".").canonicalFile
  while (dir.parentFile != null && !File(dir, "mise.toml").exists()) {
    dir = dir.parentFile
  }
  return dir
}

private fun getGeneratedDir(): File {
  val dir = File(findProjectRoot(), "generated")
  if (!dir.exists()) {
    dir.mkdirs()
  }
  return dir
}

private fun findComposioBin(): String? {
  val home = System.getProperty("user.home")
  val defaultPath = "$home/.local/bin/composio"
  if (File(defaultPath).canExecute()) {
    return defaultPath
  }

  val pathDirs = System.getenv("PATH")?.split(":") ?: emptyList()
  for (dir in pathDirs) {
    val bin = File(dir, "composio")
    if (bin.canExecute()) {
      return bin.absolutePath
    }
  }
  return null
}

private fun extractJsonFromOutput(output: String): String {
  val trimmed = output.trim()
  val startBrace = trimmed.indexOf('{')
  val startBracket = trimmed.indexOf('[')
  val startIndex = when {
    startBrace != -1 && startBracket != -1 -> minOf(startBrace, startBracket)
    startBrace != -1 -> startBrace
    startBracket != -1 -> startBracket
    else -> -1
  }
  if (startIndex == -1) {
    return "{}"
  }

  val endBrace = trimmed.lastIndexOf('}')
  val endBracket = trimmed.lastIndexOf(']')
  val endIndex = maxOf(endBrace, endBracket)
  if (endIndex == -1 || endIndex < startIndex) {
    return "{}"
  }

  val jsonText = trimmed.substring(startIndex, endIndex + 1)
  try {
    val parsed = Json.parseToJsonElement(jsonText)
    if (parsed is JsonObject) {
      val storedInFile = parsed["storedInFile"]?.jsonPrimitive?.booleanOrNull ?: false
      if (storedInFile) {
        val filePath = parsed["outputFilePath"]?.jsonPrimitive?.contentOrNull
        if (filePath != null && File(filePath).exists()) {
          return File(filePath).readText()
        }
      }
    }
  } catch (e: SerializationException) {
    System.err.println("Warning: could not parse provider output wrapper JSON: ${e.message}")
  } catch (e: IOException) {
    System.err.println("Warning: could not read stored provider output file: ${e.message}")
  } catch (e: IllegalArgumentException) {
    System.err.println("Warning: unexpected provider output JSON structure: ${e.message}")
  }

  return jsonText
}
