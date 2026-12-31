package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.required
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.Timestamp
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.FirestoreException
import com.google.cloud.firestore.SetOptions
import dev.fnc314.aijobtracker.backend.BackendService
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import dev.fnc314.aijobtracker.frontend.core.data.model.Uuid7
import dev.fnc314.aijobtracker.records.conventions.PostingSimilarity
import dev.fnc314.aijobtracker.records.parser.DocumentIdGenerator
import dev.fnc314.aijobtracker.records.parser.StatusNormalizer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException
import java.util.concurrent.ExecutionException

/**
 * CLI command that creates a new job application record from a JSON payload or file.
 */
internal class AddApplicationCommand : CliktCommand(name = "add") {
  private val jsonInput: String by option(
    "--json",
    help = "JSON string or path to JSON file containing application data",
  ).required()
  private val forceNew: Boolean by option(
    "--force-new",
    help = "Bypass Gate 0 after confirming a distinct opening",
  ).flag(default = false)

  override fun run() {
    val t = Terminal()
    RemoteDataSourceProvider.assertWritesAllowed("application creation")
    val rawContent = if (File(jsonInput).exists()) {
      File(jsonInput).readText()
    } else {
      jsonInput
    }
    try {
      executeCreation(rawContent, t)
    } catch (e: SerializationException) {
      failCreation(t, e)
    } catch (e: IllegalArgumentException) {
      failCreation(t, e)
    } catch (e: ExecutionException) {
      failCreation(t, e)
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      failCreation(t, e)
    } catch (e: FirestoreException) {
      failCreation(t, e)
    } catch (e: IOException) {
      failCreation(t, e)
    } catch (e: IllegalStateException) {
      failCreation(t, e)
    }
  }

  private fun failCreation(t: Terminal, error: Throwable): Nothing {
    t.println(red("Failed to add application: ${error.message}"))
    throw error
  }

  private fun executeCreation(rawContent: String, t: Terminal) {
    val json = Json.parseToJsonElement(rawContent).jsonObject
    val input = parseApplicationInput(json)
    val db = RemoteDataSourceProvider.remote
    val docRef = db.collection("applications").document(input.id)

    if (docRef.get().get().exists()) {
      t.println(red("Application already exists: ${input.id}"))
      return
    }
    if (!forceNew && isBlockedByGateZero(db, input, t)) {
      throw ProgramResult(GATE_ZERO_EXIT_CODE)
    }

    val companyId = DocumentIdGenerator.slug(input.company, fallback = "unknown-company")
    persistApplication(db, docRef, input, companyId)
    recalculateMetricsSafely(companyId, t)
    t.println(
      green("✓ Successfully created application: ${input.id} (${input.company} - ${input.role}) [${input.status}]"),
    )
  }

  private fun parseApplicationInput(json: JsonObject): ApplicationInput {
    val id = requireNotNull(json["id"]?.jsonPrimitive?.contentOrNull) {
      "Missing required 'id' field in JSON payload."
    }
    val company = requireNotNull(json["company"]?.jsonPrimitive?.contentOrNull) {
      "Missing required 'company' field in JSON payload."
    }
    val role = json["role"]?.jsonPrimitive?.contentOrNull ?: ""
    val status = StatusNormalizer.normalizeStatus(
      json["status"]?.jsonPrimitive?.contentOrNull ?: StatusNormalizer.UNSPECIFIED_STATUS,
    )
    return ApplicationInput(
      id = id,
      company = company,
      role = role,
      status = status,
      jobUrl = json["jobUrl"]?.jsonPrimitive?.contentOrNull
        ?: json["source"]?.jsonPrimitive?.contentOrNull,
      jobApplicationUrl = json["jobApplicationUrl"]?.jsonPrimitive?.contentOrNull,
      location = json["location"]?.jsonPrimitive?.contentOrNull,
      channel = json["channel"]?.jsonPrimitive?.contentOrNull,
    )
  }

  private fun isBlockedByGateZero(
    db: Firestore,
    input: ApplicationInput,
    t: Terminal,
  ): Boolean {
    val companySlug = DocumentIdGenerator.slug(input.company)
    val candidates = buildList {
      if (companySlug.isNotEmpty()) {
        addAll(db.collection("applications").whereEqualTo("companyId", companySlug).get().get().documents)
      }
      if (!input.jobUrl.isNullOrBlank()) {
        addAll(db.collection("applications").whereEqualTo("jobUrl", input.jobUrl).get().get().documents)
      }
    }.distinctBy { it.id }.map {
      PostingSimilarity.Candidate(
        id = it.id,
        companyId = it.getString("companyId").orEmpty(),
        role = it.getString("role").orEmpty(),
        jobUrl = it.getString("jobUrl"),
        status = it.getString("status").orEmpty(),
      )
    }
    val matches = PostingSimilarity.findSimilar(input.company, input.role, input.jobUrl, candidates)
    if (matches.isEmpty()) {
      return false
    }
    t.println(yellow("Gate 0: '${input.company} — ${input.role}' resembles existing record(s):"))
    matches.forEach { t.println(yellow("  • ${it.candidate.id} [${it.candidate.status}] — ${it.reason}")) }
    t.println(red("Blocked; nothing written. Confirm a distinct opening with --force-new."))
    return true
  }

  private fun persistApplication(
    db: Firestore,
    docRef: com.google.cloud.firestore.DocumentReference,
    input: ApplicationInput,
    companyId: String,
  ) {
    val now = Timestamp.now()
    val docData = mutableMapOf<String, Any>(
      "id" to input.id,
      "company" to input.company,
      "companyId" to companyId,
      "role" to input.role,
      "status" to input.status,
      "isOpen" to true,
      "uuid" to Uuid7.generate().toString(),
      "schemaVersion" to APPLICATION_SCHEMA_VERSION,
      "emailMessageIds" to emptyList<String>(),
      "createdAt" to now,
      "updatedAt" to now,
    )
    input.jobUrl?.let { docData["jobUrl"] = it }
    input.jobApplicationUrl?.let { docData["jobApplicationUrl"] = it }
    input.location?.takeIf { it.isNotBlank() }?.let { rawLocation ->
      val trimmed = rawLocation.trim()
      val lower = trimmed.lowercase()
      val roleLocation = when {
        "hybrid" in lower -> "HYBRID"
        "remote" in lower -> "REMOTE"
        "onsite" in lower || "on-site" in lower -> "ONSITE"
        else -> null
      }
      docData["location"] = buildMap<String, Any> {
        put("city", trimmed)
        if (roleLocation != null) {
          put("roleLocation", roleLocation)
        }
      }
    }
    input.channel?.let { docData["channel"] = it }

    docRef.set(docData).get()
    db.collection("companies").document(companyId).set(
      mapOf(
        "companyId" to companyId,
        "name" to input.company,
        "updatedAt" to now,
      ),
      SetOptions.merge(),
    ).get()

    val eventDoc = docRef.collection("events").document()
    val eventData = mapOf<String, Any>(
      "eventId" to eventDoc.id,
      "ts" to now,
      "eventType" to if (input.status == "SUBMITTED") {
        "APPLY"
      } else {
        "CORRECT_STATUS"
      },
      "actor" to "USER",
      "statusTo" to input.status,
    )
    eventDoc.set(eventData).get()
  }

  private fun recalculateMetricsSafely(companyId: String, t: Terminal) {
    try {
      BackendService.recalculateCompanyMetrics(companyId)
    } catch (e: ExecutionException) {
      t.println(yellow("Warning: could not recalculate company metrics for $companyId: ${e.message}"))
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      t.println(yellow("Warning: interrupted while recalculating company metrics for $companyId: ${e.message}"))
    } catch (e: FirestoreException) {
      t.println(yellow("Warning: could not recalculate company metrics for $companyId: ${e.message}"))
    } catch (e: IllegalStateException) {
      t.println(yellow("Warning: could not recalculate company metrics for $companyId: ${e.message}"))
    }
  }

  /** Normalized CLI input values collected for creating a new application record. */
  private data class ApplicationInput(
    /** Unique application slug identifier. */
    internal val id: String,
    /** Target company display name. */
    internal val company: String,
    /** Target role or job title. */
    internal val role: String,
    /** Normalized initial application status. */
    internal val status: String,
    /** Optional canonical job posting URL. */
    internal val jobUrl: String?,
    /** Optional direct job application portal URL. */
    internal val jobApplicationUrl: String?,
    /** Optional raw location string for the role. */
    internal val location: String?,
    /** Optional submission or referral channel. */
    internal val channel: String?,
  )

  private companion object {
    private const val APPLICATION_SCHEMA_VERSION = 9
    private const val GATE_ZERO_EXIT_CODE = 2
  }
}
