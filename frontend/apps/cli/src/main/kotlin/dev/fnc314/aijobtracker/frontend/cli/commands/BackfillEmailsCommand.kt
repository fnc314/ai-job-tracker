package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.mordant.rendering.TextColors.brightBlue
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.gray
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.rendering.TextStyles.bold
import com.github.ajalt.mordant.rendering.TextStyles.dim
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.Timestamp
import com.google.cloud.firestore.DocumentSnapshot
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException

internal class BackfillEmailsCommand : CliktCommand(name = "emails") {
    private val applyWrites: Boolean by option("--apply", help = "Apply updates to Firestore (default: dry-run)").flag(default = false)
    private val stateFilePath: String? by option("--state-file", help = "Path to gmail-sync/state.json")
    private val inboxFilePath: String? by option("--inbox-file", help = "Path to generated/gmail-inbox.json")
    private val jobLabelsFilePath: String? by option("--job-labels-file", help = "Path to generated/gmail-job-labels.json")

    private data class InboxMessage(
        val messageId: String,
        val subject: String,
        val sender: String,
        val snippet: String,
        val receivedAt: String,
    )

    private data class BackfillStats(
        var eventsWithEmail: Int = 0,
        var appsUpdated: Int = 0,
        var linksCreated: Int = 0,
        var inboxMatches: Int = 0,
    )

    override fun run() {
        val t = Terminal()
        t.println(cyan("=== Historical Email Association & Metadata Matching ==="))
        if (applyWrites) {
            RemoteDataSourceProvider.assertWritesAllowed("historical email backfill")
        } else {
            t.println(yellow("[DRY RUN MODE] Run with --apply and TRACKER_ALLOW_WRITES=1 to write changes to Firestore."))
        }

        val firmLabels = loadFirmLabels(t)
        val inboxMessages = loadInboxMessages(t)
        val appsSnap = RemoteDataSourceProvider.remote.collection("applications").get().get()
        t.println("Scanning ${appsSnap.size()} Firestore applications for event and metadata correlation...\n")

        val stats = BackfillStats()
        for (appDoc in appsSnap.documents) {
            processApplication(appDoc, firmLabels, inboxMessages, stats, t)
        }
        printSummary(stats, t)
    }

    private fun loadFirmLabels(t: Terminal): Map<String, String> {
        val jobLabelsFile = File(jobLabelsFilePath ?: "generated/gmail-job-labels.json")
        if (!jobLabelsFile.exists()) {
            t.println(gray("No job-labels file found at ${jobLabelsFile.path} (proceeding without firm label index)"))
            return emptyMap()
        }
        val firmLabels = mutableMapOf<String, String>()
        try {
            val parsed = Json.parseToJsonElement(jobLabelsFile.readText())
            val labelStrings = extractLabelNames(parsed)
            labelStrings.forEach { label ->
                if (label.startsWith("JOB/")) {
                    val firm = label.removePrefix("JOB/").lowercase().replace(" ", "").replace("-", "")
                    firmLabels[firm] = label
                }
            }
            t.println(green("Loaded ${labelStrings.size} JOB labels (${firmLabels.size} firm-specific) from ${jobLabelsFile.path}"))
        } catch (e: IOException) {
            t.println(yellow("Warning: Could not parse ${jobLabelsFile.path}: ${e.message}"))
        } catch (e: SerializationException) {
            t.println(yellow("Warning: Could not parse ${jobLabelsFile.path}: ${e.message}"))
        } catch (e: IllegalArgumentException) {
            t.println(yellow("Warning: Could not parse ${jobLabelsFile.path}: ${e.message}"))
        }
        return firmLabels
    }

    private fun extractLabelNames(parsed: JsonElement): List<String> = when (parsed) {
        is JsonArray -> parsed.mapNotNull(::extractLabelName)
        is JsonObject -> parsed["labels"]?.jsonArray?.mapNotNull(::extractLabelName) ?: emptyList()
        else -> emptyList()
    }

    private fun extractLabelName(elem: JsonElement): String? = when (elem) {
        is JsonObject -> elem["name"]?.jsonPrimitive?.contentOrNull
        is JsonPrimitive -> elem.contentOrNull
        else -> null
    }

    private fun loadInboxMessages(t: Terminal): List<InboxMessage> {
        val inboxFile = File(inboxFilePath ?: "generated/gmail-inbox.json")
        if (!inboxFile.exists()) {
            t.println(gray("No inbox file found at ${inboxFile.path} (skipping inbox metadata correlation)"))
            return emptyList()
        }
        val inboxMessages = mutableListOf<InboxMessage>()
        try {
            val parsed = Json.parseToJsonElement(inboxFile.readText()).jsonObject
            parsed["messages"]?.jsonArray?.forEach { elem ->
                val obj = elem.jsonObject
                val messageId = obj["messageId"]?.jsonPrimitive?.content ?: ""
                if (messageId.isNotBlank()) {
                    inboxMessages.add(
                        InboxMessage(
                            messageId = messageId,
                            subject = obj["subject"]?.jsonPrimitive?.content ?: "",
                            sender = obj["sender"]?.jsonPrimitive?.content ?: "",
                            snippet = obj["snippet"]?.jsonPrimitive?.content ?: "",
                            receivedAt = obj["receivedAt"]?.jsonPrimitive?.content ?: "",
                        ),
                    )
                }
            }
            t.println(green("Loaded ${inboxMessages.size} cached inbox messages from ${inboxFile.path}"))
        } catch (e: IOException) {
            t.println(yellow("Warning: Could not parse ${inboxFile.path}: ${e.message}"))
        } catch (e: SerializationException) {
            t.println(yellow("Warning: Could not parse ${inboxFile.path}: ${e.message}"))
        } catch (e: IllegalArgumentException) {
            t.println(yellow("Warning: Could not parse ${inboxFile.path}: ${e.message}"))
        }
        return inboxMessages
    }

    private fun processApplication(
        appDoc: DocumentSnapshot,
        firmLabels: Map<String, String>,
        inboxMessages: List<InboxMessage>,
        stats: BackfillStats,
        t: Terminal,
    ) {
        val appData = appDoc.data.orEmpty()
        val company = (appData["company"] as? String)?.trim() ?: ""
        val existingEmailIds = ((appData["emailMessageIds"] as? List<*>) ?: emptyList<Any>())
            .map { it.toString() }
            .toMutableSet()
        val initialSize = existingEmailIds.size

        collectEventEmailIds(appDoc, existingEmailIds, stats)
        correlateInboxMessages(company, firmLabels, inboxMessages, existingEmailIds, stats, t)

        val newlyAdded = existingEmailIds.size - initialSize
        if (newlyAdded > 0) {
            stats.appsUpdated++
            stats.linksCreated += newlyAdded
            t.println("  ✓ ${appDoc.id}: associating $newlyAdded email message IDs (total linked: ${existingEmailIds.size})")
            if (applyWrites) {
                appDoc.reference.update(
                    mapOf(
                        "emailMessageIds" to existingEmailIds.toList(),
                        "updatedAt" to Timestamp.now(),
                    ),
                ).get()
            }
        }
    }

    private fun collectEventEmailIds(
        appDoc: DocumentSnapshot,
        existingEmailIds: MutableSet<String>,
        stats: BackfillStats,
    ) {
        val eventsSnap = appDoc.reference.collection("events").get().get()
        for (evDoc in eventsSnap.documents) {
            val emailId = evDoc.getString("emailMessageId")
            if (!emailId.isNullOrBlank()) {
                stats.eventsWithEmail++
                existingEmailIds.add(emailId)
            }
        }
    }

    private fun correlateInboxMessages(
        company: String,
        firmLabels: Map<String, String>,
        inboxMessages: List<InboxMessage>,
        existingEmailIds: MutableSet<String>,
        stats: BackfillStats,
        t: Terminal,
    ) {
        if (company.length < MIN_COMPANY_MATCH_LENGTH || inboxMessages.isEmpty()) return
        val normalizedCompany = company.lowercase().replace(" ", "").replace("-", "")
        val associatedJobLabel = firmLabels[normalizedCompany]
        val companyRegex = Regex("\\b${Regex.escape(company)}\\b", RegexOption.IGNORE_CASE)

        val matchingMessages = inboxMessages.filter { msg ->
            isRelevantCompanyMessage(msg, companyRegex)
        }
        for (msg in matchingMessages) {
            if (existingEmailIds.add(msg.messageId)) {
                stats.inboxMatches++
                val labelBadge = associatedJobLabel?.let { brightBlue("($it)") }.orEmpty()
                t.println(
                    "  • Matched [${cyan(msg.messageId)}] -> ${bold(company)} $labelBadge " +
                        dim("Subj: ${msg.subject.take(SUBJECT_PREVIEW_MAX_CHARS)}"),
                )
            }
        }
    }

    private fun isRelevantCompanyMessage(msg: InboxMessage, companyRegex: Regex): Boolean {
        val subLower = msg.subject.lowercase()
        val bodyLower = msg.snippet.lowercase()
        val isNoise = NOISE_PATTERNS.any { subLower.contains(it) }
        val hasCue = APPLICATION_CUES.any { subLower.contains(it) || bodyLower.contains(it) }
        val matchesCompany = companyRegex.containsMatchIn(msg.subject) || companyRegex.containsMatchIn(msg.sender)
        return !isNoise && hasCue && matchesCompany
    }

    private fun printSummary(stats: BackfillStats, t: Terminal) {
        t.println("\n" + cyan("=== Backfill Summary ==="))
        t.println("Timeline events found with email IDs: ${stats.eventsWithEmail}")
        t.println("Inbox messages correlated via metadata: ${stats.inboxMatches}")
        t.println("Total applications updated: ${stats.appsUpdated}")
        t.println("Total email associations established: ${stats.linksCreated}")

        if (applyWrites) {
            t.println(green("✓ Successfully committed backfilled email associations to Firestore."))
        } else {
            t.println(yellow("Dry run complete. No modifications were written to Firestore."))
        }
    }

    private companion object {
        private const val MIN_COMPANY_MATCH_LENGTH = 3
        private const val SUBJECT_PREVIEW_MAX_CHARS = 65

        private val APPLICATION_CUES = listOf(
            "application", "applied", "applying", "thank you for your interest",
            "thank you for applying", "update on your", "received your application",
            "we got your application", "closed your application", "interview",
            "meet and greet", "next steps", "talent community", "role at ",
            "mobile role", "invitation to interview", "offer", "regarding your application",
        )

        private val NOISE_PATTERNS = listOf(
            "receipt", "order receipt", "payment", "refund", "invoice",
            "deposit", "account linking", "digital wallet", "statement",
            "security alert", "sign-in", "free cloud usage", "cookies",
            "see hiring trends", "impressions last week", "posts got",
            "new jobs similar to", "alert for", "may want to hire you",
            "are you still interested in these jobs", "talent scout digest",
        )
    }
}
