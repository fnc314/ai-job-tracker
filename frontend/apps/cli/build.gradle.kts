import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.TimeUnit
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

plugins {
  alias(tools.plugins.projects.kotlin.jvm)
  alias(libs.plugins.kotlinSerialization)
  application
}

application {
    mainClass.set("dev.fnc314.aijobtracker.frontend.cli.MainKt")
}

abstract class SyncScoringWeightsSnapshotTask : DefaultTask() {
    @get:Input
    @get:Optional
    abstract val backendUrl: Property<String>

    @get:Input
    @get:Optional
    abstract val apiKey: Property<String>

    @get:Input
    abstract val projectId: Property<String>

    @get:Input
    abstract val skipLiveFetch: Property<Boolean>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    private fun canonicalDefaultSnapshot(): Map<String, Any> = linkedMapOf(
        "schemaVersion" to 15,
        "updatedAt" to "",
        "weights" to linkedMapOf(
            "dimensions" to linkedMapOf(
                "technical" to 0.30,
                "experience" to 0.25,
                "behavioral" to 0.15,
                "career" to 0.30,
            ),
            "multipliers" to linkedMapOf(
                "roleLevel" to 1.0,
                "sector" to 1.0,
                "location" to 1.0,
            ),
            "location" to linkedMapOf(
                "override" to false,
                "maxPenalty" to 15,
                "hybridPenaltyFactor" to 0.5,
                "bonuses" to linkedMapOf(
                    "tier1" to 8,
                    "tier2" to 5,
                    "tier3" to 2,
                ),
                "penalties" to linkedMapOf(
                    "moderateConservative" to -5,
                    "strongConservative" to -12,
                    "smallCityHighCol" to -8,
                ),
                "baseline" to linkedMapOf(
                    "population" to 303255,
                    "landAreaSqMi" to 55.4,
                    "colIndex" to 100.0,
                ),
                "tiers" to linkedMapOf(
                    "tier1" to listOf("remote", "pittsburgh"),
                    "tier2" to listOf(
                        "new york", "nyc", "manhattan", "brooklyn", "chicago",
                        "washington dc", "washington, dc", "district of columbia", "atlanta",
                        "san francisco", "sf", "los angeles", "la", "philadelphia", "philly",
                        "denver", "san jose", "san diego", "mountain view", "palo alto",
                        "menlo park", "sunnyvale", "santa clara", "cupertino", "redwood city",
                        "san mateo", "fremont", "oakland", "berkeley", "south san francisco",
                        "santa monica", "culver city", "burbank", "pasadena", "el segundo",
                        "playa vista", "irvine", "glendale", "long beach", "costa mesa",
                        "venice", "beverly hills", "west hollywood", "anaheim",
                    ),
                    "tier3" to listOf(
                        "miami", "seattle", "portland", "boston", "cambridge", "somerville",
                        "minneapolis", "st. paul", "saint paul", "columbus", "cleveland",
                        "cincinnati", "baltimore", "madison", "ann arbor", "sacramento",
                        "bellevue", "redmond",
                    ),
                ),
                "regions" to linkedMapOf(
                    "progressiveIslands" to listOf(
                        "atlanta", "miami", "columbus", "cleveland", "cincinnati",
                        "austin", "chapel hill", "durham", "asheville", "savannah",
                        "st. petersburg",
                    ),
                    "moderateConservativeStates" to listOf(
                        "NC", "SC", "GA", "OH", "AZ", "NE", "IA", "KS", "MT", "AK",
                    ),
                    "strongConservativeStates" to listOf(
                        "TX", "FL", "TN", "AL", "MS", "LA", "AR", "OK", "MO", "IN",
                        "KY", "WV", "ID", "WY", "ND", "SD", "UT",
                    ),
                ),
                "customCityAdjustments" to emptyMap<String, Int>(),
            ),
        ),
    )

    private fun decodeFirestoreValue(value: Any?): Any? {
        val map = value as? Map<*, *> ?: return null
        return when {
            map.containsKey("stringValue") -> map["stringValue"]?.toString()
            map.containsKey("booleanValue") -> map["booleanValue"] as? Boolean
            map.containsKey("integerValue") -> map["integerValue"]?.toString()?.toLongOrNull()
            map.containsKey("doubleValue") -> map["doubleValue"]?.toString()?.toDoubleOrNull()
            map.containsKey("timestampValue") -> map["timestampValue"]?.toString()
            map.containsKey("nullValue") -> null
            map.containsKey("arrayValue") -> {
                val arr = map["arrayValue"] as? Map<*, *>
                val values = arr?.get("values") as? List<*> ?: emptyList<Any?>()
                values.map { decodeFirestoreValue(it) }
            }
            map.containsKey("mapValue") -> {
                val inner = map["mapValue"] as? Map<*, *>
                val fields = inner?.get("fields") as? Map<*, *> ?: emptyMap<Any?, Any?>()
                fields.entries.associate { (k, v) -> k.toString() to decodeFirestoreValue(v) }
            }
            else -> null
        }
    }

    private fun tryFetchBackend(client: HttpClient): String? {
        val url = backendUrl.orNull?.trim()?.trimEnd('/').orEmpty()
        if (url.isEmpty()) return null
        return runCatching {
            val builder = HttpRequest.newBuilder(URI.create("$url/settings/scoring-weights"))
                .timeout(Duration.ofSeconds(3))
                .GET()
            apiKey.orNull?.takeIf { it.isNotBlank() }?.let { key ->
                builder.header("X-Api-Key", key)
            }
            val response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString())
            if (response.statusCode() in 200..299 && response.body().contains("\"weights\"")) {
                response.body()
            } else {
                null
            }
        }.getOrNull()
    }

    private fun printGcloudAccessToken(): String? = runCatching {
        val process = ProcessBuilder("gcloud", "auth", "application-default", "print-access-token")
            .redirectErrorStream(true)
            .start()
        if (!process.waitFor(3, TimeUnit.SECONDS) || process.exitValue() != 0) return null
        process.inputStream.bufferedReader().readText().trim().takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun tryFetchFirestore(client: HttpClient): String? {
        val token = printGcloudAccessToken() ?: return null
        val project = projectId.get()
        return runCatching {
            val endpoint = "https://firestore.googleapis.com/v1/projects/$project/databases/(default)/documents/meta/scoring-weights"
            val request = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(3))
                .header("Authorization", "Bearer $token")
                .GET()
                .build()
            val response = client.send(request, HttpResponse.BodyHandlers.ofString())
            if (response.statusCode() !in 200..299) return null
            val parsed = JsonSlurper().parseText(response.body()) as? Map<*, *> ?: return null
            val fields = parsed["fields"] as? Map<*, *> ?: return null
            val decoded = fields.entries.associate { (k, v) -> k.toString() to decodeFirestoreValue(v) }
            if (decoded["weights"] == null && decoded["dimensions"] == null) return null
            JsonOutput.prettyPrint(JsonOutput.toJson(decoded))
        }.getOrNull()
    }

    @TaskAction
    fun generate() {
        val dir = outputDir.get().asFile
        dir.mkdirs()
        val snapshotFile = File(dir, "scoring-weights-snapshot.json")

        val liveJson = if (skipLiveFetch.get()) {
            null
        } else {
            val client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build()
            tryFetchBackend(client) ?: tryFetchFirestore(client)
        }

        if (liveJson != null) {
            snapshotFile.writeText(liveJson)
            logger.info("[syncScoringWeightsSnapshot] Synced live scoring-weights snapshot into ${snapshotFile.path}")
        } else {
            snapshotFile.writeText(JsonOutput.prettyPrint(JsonOutput.toJson(canonicalDefaultSnapshot())))
            logger.info("[syncScoringWeightsSnapshot] Live Firestore unavailable; wrote canonical default snapshot to ${snapshotFile.path}")
        }
    }
}

val syncScoringWeightsSnapshot = tasks.register<SyncScoringWeightsSnapshotTask>("syncScoringWeightsSnapshot") {
    group = "build"
    description = "Snapshots active Firestore meta/scoring-weights (with default fallback) into CLI resources"
    backendUrl.set(providers.environmentVariable("JOB_TRACKER_BACKEND_URL"))
    apiKey.set(providers.environmentVariable("JOB_TRACKER_API_KEY"))
    projectId.set(
        providers.environmentVariable("GOOGLE_CLOUD_PROJECT")
            .orElse(providers.environmentVariable("FIREBASE_PROJECT_ID"))
            .orElse("dev-fnc314-ai-job-tracker"),
    )
    skipLiveFetch.set(
        providers.environmentVariable("SCORING_WEIGHTS_SNAPSHOT_SKIP")
            .map { it.equals("true", ignoreCase = true) || it == "1" }
            .orElse(false),
    )
    outputDir.set(layout.buildDirectory.dir("generated/resources/scoring-weights"))
}

sourceSets.named("main") {
    resources.srcDir(syncScoringWeightsSnapshot.flatMap { it.outputDir })
}

tasks.named("processResources") {
    dependsOn(syncScoringWeightsSnapshot)
}

dependencies {
  implementation(local.records.proto)
  implementation(local.records.parser)
  implementation(local.records.conventions)
  implementation(projects.core.data)
  implementation(libs.clikt)
  implementation(libs.mordant)
  implementation(libs.firebase.admin)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.datetime)
  implementation(libs.kotlinx.serialization.json)
  // backend modules published by composite build
  implementation(local.backend.company.metadata.enrichment)
  implementation(local.backend.job.post.scraping)
  implementation(local.backend.job.post.ranking)
  implementation(local.backend.email.classification)
  implementation(local.backend.service)
  implementation(local.backend.artifact.compilation)
  implementation(local.backend.ai.client)

  testImplementation(kotlin("test"))
}
