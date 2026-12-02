package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.optional
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.firestore.SetOptions
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException

/**
 * Command to restore or import tracker applications and collections from JSON, NDJSON, or backup files.
 */
public class ImportCommand : CliktCommand(name = "import") {
    private val filePath: String? by argument("file", help = "Path to backup file (JSON or NDJSON)").optional()
    private val fileOption: String? by option("--file", "-f", help = "Path to backup file (JSON or NDJSON)")
    private val dryRun: Boolean by option("--dry-run", help = "Validate and preview without writing").flag(default = false)

    override fun run() {
        val t = Terminal()
        val path = filePath ?: fileOption
        if (path.isNullOrBlank()) {
            t.println(red("Error: input file path is required. Usage: tracker import <file> or --file <file>"))
            return
        }

        val file = File(path)
        if (!file.exists()) {
            t.println(red("Error: file not found at ${file.absolutePath}"))
            return
        }
        if (!dryRun) {
            RemoteDataSourceProvider.assertWritesAllowed("tracker database restore/import")
        }

        t.println(cyan("Reading backup payload from ${file.name}..."))
        val records = parseBackupFile(file, t) ?: return
        t.println("Parsed ${records.size} record(s) from backup.")

        if (dryRun) {
            t.println(green("✓ [dry-run] Validated ${records.size} application record(s). No writes performed."))
            return
        }

        val db = RemoteDataSourceProvider.remote
        var count = 0
        for (rec in records) {
            val id = rec["id"]?.toString() ?: continue
            db.collection("applications").document(id).set(rec, SetOptions.merge()).get()
            count++
        }
        t.println(green("✓ Successfully imported and restored $count application record(s) into Firestore."))
    }

    private fun parseBackupFile(file: File, t: Terminal): List<Map<String, Any?>>? {
        val lines = file.readLines().filter { it.isNotBlank() }
        val firstLine = lines.firstOrNull().orEmpty()
        return if (lines.size > 1 && firstLine.startsWith("{")) {
            parseNdjsonLines(lines, t)
        } else {
            parseJsonPayload(file.readText(), t)
        }
    }

    private fun parseNdjsonLines(lines: List<String>, t: Terminal): List<Map<String, Any?>> {
        val records = mutableListOf<Map<String, Any?>>()
        for (line in lines) {
            try {
                records.add(jsonObjectToMap(Json.parseToJsonElement(line).jsonObject))
            } catch (e: SerializationException) {
                t.println(yellow("Warning: skipping invalid JSON line: ${e.message}"))
            } catch (e: IllegalArgumentException) {
                t.println(yellow("Warning: skipping invalid JSON line: ${e.message}"))
            }
        }
        return records
    }

    private fun parseJsonPayload(fullText: String, t: Terminal): List<Map<String, Any?>>? = try {
        val element = Json.parseToJsonElement(fullText)
        when {
            element is JsonObject && element.containsKey("applications") -> {
                val appsArray = element["applications"]?.jsonArray ?: JsonArray(emptyList())
                appsArray.map { jsonObjectToMap(it.jsonObject) }
            }
            element is JsonObject -> listOf(jsonObjectToMap(element))
            else -> emptyList()
        }
    } catch (e: SerializationException) {
        t.println(red("Error parsing JSON payload: ${e.message}"))
        null
    } catch (e: IllegalArgumentException) {
        t.println(red("Error parsing JSON payload: ${e.message}"))
        null
    } catch (e: IOException) {
        t.println(red("Error reading JSON payload: ${e.message}"))
        null
    }

    private fun jsonObjectToMap(obj: JsonObject): Map<String, Any?> =
        obj.mapValues { (_, v) -> v.jsonPrimitive.contentOrNull }
}
