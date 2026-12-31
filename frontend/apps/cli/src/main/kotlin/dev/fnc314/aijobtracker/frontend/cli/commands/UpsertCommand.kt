package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.required
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.Timestamp
import com.google.cloud.firestore.DocumentReference
import com.google.cloud.firestore.FirestoreException
import com.google.cloud.firestore.SetOptions
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import dev.fnc314.aijobtracker.frontend.core.data.model.Uuid7
import dev.fnc314.aijobtracker.records.parser.DocumentIdGenerator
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
 * CLI command that creates or updates an application document from a JSON payload or file.
 */
internal class UpsertCommand : CliktCommand(name = "upsert") {
  private val jsonInput: String by option(
    "--json",
    help = "JSON string or path to JSON file containing application data",
  ).required()
  private val dryRun: Boolean by option("--dry-run", help = "Resolve and validate only without writing").flag()

  override fun run() {
    val t = Terminal()
    if (!dryRun) {
      RemoteDataSourceProvider.assertWritesAllowed("application upsert")
    }

    val rawContent = if (File(jsonInput).exists()) {
      File(jsonInput).readText()
    } else {
      jsonInput
    }
    try {
      executeUpsert(rawContent, t)
    } catch (e: SerializationException) {
      failUpsert(t, e)
    } catch (e: IllegalArgumentException) {
      failUpsert(t, e)
    } catch (e: ExecutionException) {
      failUpsert(t, e)
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      failUpsert(t, e)
    } catch (e: FirestoreException) {
      failUpsert(t, e)
    } catch (e: IOException) {
      failUpsert(t, e)
    } catch (e: IllegalStateException) {
      failUpsert(t, e)
    }
  }

  private fun failUpsert(t: Terminal, error: Throwable): Nothing {
    t.println(red("Failed to upsert application: ${error.message}"))
    throw error
  }

  private fun executeUpsert(rawContent: String, t: Terminal) {
    val json = Json.parseToJsonElement(rawContent).jsonObject
    val company = requireNotNull(json["company"]?.jsonPrimitive?.contentOrNull) {
      "Missing required 'company' field in JSON payload."
    }
    val role = json["role"]?.jsonPrimitive?.contentOrNull ?: ""
    val id = json["id"]?.jsonPrimitive?.contentOrNull ?: DocumentIdGenerator.documentId(company, role)
    val status = json["status"]?.jsonPrimitive?.contentOrNull ?: "APPLIED"

    val db = RemoteDataSourceProvider.remote
    val docRef = db.collection("applications").document(id)
    val exists = docRef.get().get().exists()

    if (dryRun) {
      t.println(yellow("[Dry Run] Would upsert application '$id' (exists: $exists)"))
      return
    }

    persistUpsert(db, docRef, id, company, role, status, json, exists, t)
  }

  private fun persistUpsert(
    db: com.google.cloud.firestore.Firestore,
    docRef: DocumentReference,
    id: String,
    company: String,
    role: String,
    status: String,
    json: JsonObject,
    exists: Boolean,
    t: Terminal,
  ) {
    val now = Timestamp.now()
    val companyId = DocumentIdGenerator.slug(company, fallback = "unknown-company")
    val docData = mutableMapOf<String, Any>(
      "id" to id,
      "company" to company,
      "companyId" to companyId,
      "role" to role,
      "status" to status,
      "isOpen" to true,
      "updatedAt" to now,
    )
    if (!exists) {
      docData["uuid"] = Uuid7.generate().toString()
      docData["schemaVersion"] = UPSERT_SCHEMA_VERSION
      docData["emailMessageIds"] = emptyList<String>()
      docData["createdAt"] = now
    }
    json["jobUrl"]?.jsonPrimitive?.contentOrNull?.let { docData["jobUrl"] = it }
    json["jobApplicationUrl"]?.jsonPrimitive?.contentOrNull?.let { docData["jobApplicationUrl"] = it }
    json["location"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { rawLocation ->
      docData["location"] = parseLocationMap(rawLocation)
    }
    json["channel"]?.jsonPrimitive?.contentOrNull?.let { docData["channel"] = it }

    docRef.set(docData, SetOptions.merge()).get()
    db.collection("companies").document(companyId).set(
      mapOf("companyId" to companyId, "name" to company, "updatedAt" to now),
      SetOptions.merge(),
    ).get()

    if (!exists) {
      val eventDoc = docRef.collection("events").document()
      eventDoc.set(
        mapOf<String, Any>(
          "eventId" to eventDoc.id,
          "ts" to now,
          "eventType" to "APPLY",
          "actor" to "USER",
          "statusTo" to status,
        ),
      ).get()
      t.println(green("✓ Successfully created application: $id ($company - $role)"))
    } else {
      t.println(green("✓ Successfully updated application: $id ($company - $role)"))
    }
  }

  private fun parseLocationMap(raw: String): Map<String, Any> {
    val trimmed = raw.trim()
    val lower = trimmed.lowercase()
    val roleLocation = when {
      "hybrid" in lower -> "HYBRID"
      "remote" in lower -> "REMOTE"
      "onsite" in lower || "on-site" in lower -> "ONSITE"
      else -> null
    }
    return buildMap {
      put("city", trimmed)
      if (roleLocation != null) {
        put("roleLocation", roleLocation)
      }
    }
  }

  private companion object {
    private const val UPSERT_SCHEMA_VERSION = 9
  }
}
