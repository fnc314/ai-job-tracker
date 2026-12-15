package dev.fnc314.aijobtracker.backend.service

import com.google.cloud.Timestamp
import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.FirestoreException
import com.google.cloud.firestore.SetOptions
import com.google.firebase.FirebaseException
import dev.fnc314.aijobtracker.backend.BackendBootstrap
import dev.fnc314.aijobtracker.records.parser.CompanySectorNormalizer
import dev.fnc314.aijobtracker.records.parser.DocumentIdGenerator
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URISyntaxException
import java.time.Duration
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.concurrent.ExecutionException

private const val MAX_HUNTER_CREDITS: Int = 45
private const val SIX_MONTHS_DAYS: Long = 183L
private const val HUNTER_CONNECT_TIMEOUT_MS: Int = 5000
private const val HUNTER_READ_TIMEOUT_MS: Int = 10000
private const val HTTP_OK_STATUS: Int = 200

/**
 * Handles company creation, Hunter.io enrichment lookup, and batch enrichment.
 */
internal object CompanyEnrichmentService {
  private val hunterJson = Json { ignoreUnknownKeys = true }

  internal fun batchEnrichCompanies(): Map<String, Any> {
    val snapshot = BackendBootstrap.remoteDatabase.collection("companies").get().get()
    val sixMonthsAgo = Instant.now().minus(Duration.ofDays(SIX_MONTHS_DAYS))
    val state = BatchEnrichState()

    for (doc in snapshot.documents) {
      processCompanyForBatch(doc, sixMonthsAgo, state)
    }

    return mapOf(
      "status" to "SUCCESS",
      "enriched" to state.enriched,
      "skipped" to state.skipped,
      "errors" to state.errors,
      "creditsUsed" to state.creditsUsed,
      "creditsRemaining" to (MAX_HUNTER_CREDITS - state.creditsUsed),
      "errorDetails" to state.errorDetails,
      "timestamp" to Timestamp.now().toString(),
    )
  }

  private fun processCompanyForBatch(
    doc: DocumentSnapshot,
    sixMonthsAgo: Instant,
    state: BatchEnrichState,
  ) {
    if (state.creditsUsed >= MAX_HUNTER_CREDITS) {
      println("Credit budget reached ($MAX_HUNTER_CREDITS credits). Stopping enrichment.")
      state.skipped++
      return
    }

    val data = doc.data.orEmpty()
    if (isFullyEnrichedRecently(data, sixMonthsAgo)) {
      state.skipped++
      return
    }

    try {
      state.creditsUsed++
      val wasUpdated = enrichCompanyDocWithHunter(doc.id, data)
      if (wasUpdated) state.enriched++ else state.skipped++
    } catch (e: IOException) {
      state.recordError(doc.id, e)
    } catch (e: SerializationException) {
      state.recordError(doc.id, e)
    } catch (e: FirestoreException) {
      state.recordError(doc.id, e)
    } catch (e: FirebaseException) {
      state.recordError(doc.id, e)
    } catch (e: ExecutionException) {
      state.recordError(doc.id, e)
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      state.recordError(doc.id, e)
    } catch (e: IllegalArgumentException) {
      state.recordError(doc.id, e)
    } catch (e: IllegalStateException) {
      state.recordError(doc.id, e)
    }
  }

  private fun enrichCompanyDocWithHunter(companyId: String, data: Map<String, Any?>): Boolean {
    val companyName = (data["name"] as? String) ?: companyId
    val website = (data["website"] as? String) ?: run {
      val domain = companyName.lowercase().replace(Regex("[^a-z0-9]+"), ".")
      "https://www.$domain.com"
    }

    val hunterResult = fetchHunterCompanyInfo(website)
    if (hunterResult.isEmpty()) {
      val resolvedSector = CompanySectorNormalizer.normalize(
        companyId = companyId,
        companyName = companyName,
      ).name
      val res = enrichCompany(
        CompanyEnrichmentRequest(companyId = companyId, companyName = companyName, industry = resolvedSector),
      )
      return res["updated"] as? Boolean == true
    }

    val request = buildEnrichmentRequestFromHunter(companyId, companyName, null, hunterResult)
    return enrichCompany(request)["updated"] as? Boolean == true
  }

  private fun isFullyEnrichedRecently(data: Map<String, Any?>, sixMonthsAgo: Instant): Boolean {
    val hasSector = !(data["sector"] as? String).isNullOrBlank()
    val hasLinkedinUrl = !(data["linkedinUrl"] as? String).isNullOrBlank()
    val hasHunterIoId = !(data["hunterIoId"] as? String).isNullOrBlank()
    if (!hasSector || !hasLinkedinUrl || !hasHunterIoId) return false

    return when (val lastEnrichedAt = data["lastHunterEnrichedAt"]) {
      is Timestamp -> lastEnrichedAt.toDate().toInstant().isAfter(sixMonthsAgo)
      is String -> parseInstantSafe(lastEnrichedAt)?.isAfter(sixMonthsAgo) ?: false
      else -> false
    }
  }

  private fun parseInstantSafe(raw: String): Instant? = try {
    Instant.parse(raw)
  } catch (_: DateTimeParseException) {
    null
  }

  private fun fetchHunterCompanyInfo(website: String): Map<String, Any?> {
    val apiKey = System.getenv("HUNTER_IO_API_KEY")
    if (apiKey.isNullOrBlank()) return emptyMap()

    val domain = extractDomain(website)
    val apiUrl = "https://api.hunter.io/v2/companies/find?domain=$domain&api_key=$apiKey"
    val connection = URI(apiUrl).toURL().openConnection() as HttpURLConnection
    connection.requestMethod = "GET"
    connection.connectTimeout = HUNTER_CONNECT_TIMEOUT_MS
    connection.readTimeout = HUNTER_READ_TIMEOUT_MS

    try {
      if (connection.responseCode == HTTP_OK_STATUS) {
        val response = connection.inputStream.bufferedReader().readText()
        val data = hunterJson.parseToJsonElement(response).jsonObject["data"]?.jsonObject ?: return emptyMap()
        return parseHunterPayload(data)
      }
    } finally {
      connection.disconnect()
    }
    return emptyMap()
  }

  private fun extractDomain(website: String): String {
    val fallback = website.removePrefix("https://").removePrefix("http://").removePrefix("www.").split("/").first()
    return try {
      URI(website).host?.removePrefix("www.") ?: fallback
    } catch (_: URISyntaxException) {
      fallback
    } catch (_: IllegalArgumentException) {
      fallback
    }
  }

  private fun parseHunterPayload(data: JsonObject): Map<String, Any?> {
    val category = data["category"]?.jsonObject
    val geo = data["geo"]?.jsonObject
    val metrics = data["metrics"]?.jsonObject

    return mapOf(
      "hunter_io_id" to data["id"]?.jsonPrimitive?.contentOrNull,
      "name" to data["name"]?.jsonPrimitive?.contentOrNull,
      "industry" to category?.get("industry")?.jsonPrimitive?.contentOrNull,
      "subIndustry" to category?.get("subIndustry")?.jsonPrimitive?.contentOrNull,
      "sector" to category?.get("sector")?.jsonPrimitive?.contentOrNull,
      "linkedin_handle" to data["linkedin"]?.jsonObject?.get("handle")?.jsonPrimitive?.contentOrNull,
      "twitter_handle" to data["twitter"]?.jsonObject?.get("handle")?.jsonPrimitive?.contentOrNull,
      "crunchbase_handle" to data["crunchbase"]?.jsonObject?.get("handle")?.jsonPrimitive?.contentOrNull,
      "logo_url" to data["logo"]?.jsonPrimitive?.contentOrNull,
      "description" to data["description"]?.jsonPrimitive?.contentOrNull,
      "foundedYear" to data["foundedYear"]?.jsonPrimitive?.contentOrNull?.toIntOrNull(),
      "companyType" to data["companyType"]?.jsonPrimitive?.contentOrNull,
      "employees" to metrics?.get("employees")?.jsonPrimitive?.contentOrNull,
      "employeesCount" to metrics?.get("employeesCount")?.jsonPrimitive?.contentOrNull?.toIntOrNull(),
      "location" to data["location"]?.jsonPrimitive?.contentOrNull,
      "city" to geo?.get("city")?.jsonPrimitive?.contentOrNull,
      "state" to geo?.get("state")?.jsonPrimitive?.contentOrNull,
      "country" to geo?.get("country")?.jsonPrimitive?.contentOrNull,
      "tags" to data["tags"]?.jsonArray?.map { it.jsonPrimitive.content },
      "raised" to metrics?.get("raised")?.jsonPrimitive?.contentOrNull?.toLongOrNull(),
    )
  }

  internal fun addCompany(name: String, website: String?): Map<String, Any?> {
    val db = BackendBootstrap.remoteDatabase
    val slug = DocumentIdGenerator.slug(name, fallback = "unknown-company")
    val companyDoc = db.collection("companies").document(slug)
    val existingSnap = companyDoc.get().get()

    if (existingSnap.exists()) {
      return mapOf("status" to "EXISTS", "companyId" to slug, "company" to existingSnap.data)
    }

    val normalizedWebsite = website?.takeIf { it.isNotBlank() }?.removeSuffix("/")
    val now = Timestamp.now()
    val payload = mutableMapOf<String, Any>(
      "companyId" to slug,
      "name" to name,
      "createdAt" to now,
      "updatedAt" to now,
    )
    if (normalizedWebsite != null) {
      payload["website"] = normalizedWebsite
      payload["careersUrl"] = "$normalizedWebsite/careers"
    }

    companyDoc.set(payload).get()
    val finalDoc = companyDoc.get().get().data ?: payload
    return mapOf("status" to "CREATED", "companyId" to slug, "company" to finalDoc)
  }

  internal fun ensureCompanyEnriched(
    companyName: String,
    websiteHint: String?,
    linkedinUrlHint: String?,
  ): Map<String, Any?> {
    val companyId = DocumentIdGenerator.slug(companyName, fallback = "unknown-company")
    val compRef = BackendBootstrap.remoteDatabase.collection("companies").document(companyId)
    val snap = compRef.get().get()
    val existingData = if (snap.exists()) snap.data.orEmpty() else emptyMap()
    val sixMonthsAgo = Instant.now().minus(Duration.ofDays(SIX_MONTHS_DAYS))

    if (!websiteHint.isNullOrBlank() && (existingData["website"] as? String).isNullOrBlank()) {
      compRef.set(mapOf("website" to websiteHint.removeSuffix("/")), SetOptions.merge()).get()
    }
    if (isFullyEnrichedRecently(existingData, sixMonthsAgo)) {
      return existingData
    }

    val hunterResult = lookupHunterWithFallback(companyId, websiteHint, existingData)
    val officialName = (hunterResult["name"] as? String)?.takeIf { it.isNotBlank() }
      ?: (existingData["name"] as? String)?.takeIf { it.isNotBlank() }
      ?: companyName
    val request = buildEnrichmentRequestFromHunter(companyId, officialName, linkedinUrlHint, hunterResult)
    val enrichResult = enrichCompany(request)
    val enrichedCompany = enrichResult["company"] as? Map<*, *> ?: return existingData
    return enrichedCompany.entries.mapNotNull { (key, value) ->
      (key as? String)?.let { it to value }
    }.toMap()
  }

  private fun lookupHunterWithFallback(
    companyId: String,
    websiteHint: String?,
    existingData: Map<String, Any?>,
  ): Map<String, Any?> {
    val rawDomainHost =
      websiteHint?.takeIf { it.isNotBlank() } ?: (existingData["website"] as? String)?.takeIf { it.isNotBlank() }
    val fallbackComWebsite = "https://www.${companyId.replace("-", "")}.com"
    val normalizedCandidate = rawDomainHost?.let { hint ->
      val lower = hint.lowercase()
      if (lower.endsWith(".jobs") || lower.endsWith(".careers")) fallbackComWebsite else hint
    }
    val lookupWebsite = normalizedCandidate ?: fallbackComWebsite
    val primary = runCatching { fetchHunterCompanyInfo(lookupWebsite) }.getOrDefault(emptyMap())
    if (primary.isNotEmpty() || lookupWebsite == fallbackComWebsite) return primary
    return runCatching { fetchHunterCompanyInfo(fallbackComWebsite) }.getOrDefault(emptyMap())
  }

  private fun buildEnrichmentRequestFromHunter(
    companyId: String,
    officialName: String,
    linkedinUrlHint: String?,
    hunterResult: Map<String, Any?>,
  ): CompanyEnrichmentRequest {
    val hunterIndustry = hunterResult["industry"] as? String
    val hunterSector = hunterResult["sector"] as? String
    val resolvedLinkedinUrl = (hunterResult["linkedin_handle"] as? String)?.takeIf { it.isNotBlank() }?.let {
      if (it.startsWith("http")) it else "https://www.linkedin.com/${it.trimStart('/')}"
    } ?: linkedinUrlHint?.takeIf { it.isNotBlank() }

    val resolvedSector = CompanySectorNormalizer.normalize(
      companyId = companyId,
      industryOrSector = hunterIndustry ?: hunterSector,
      companyName = officialName,
    ).name

    return CompanyEnrichmentRequest(
      companyId = companyId,
      companyName = officialName,
      linkedinUrl = resolvedLinkedinUrl,
      industry = hunterIndustry ?: hunterSector ?: resolvedSector,
      logoUrl = hunterResult["logo_url"] as? String,
      hunterIoId = hunterResult["hunter_io_id"] as? String,
      description = hunterResult["description"] as? String,
      foundedYear = hunterResult["foundedYear"] as? Int,
      companyType = hunterResult["companyType"] as? String,
      employees = hunterResult["employees"] as? String,
      employeesCount = hunterResult["employeesCount"] as? Int,
      location = hunterResult["location"] as? String,
      city = hunterResult["city"] as? String,
      state = hunterResult["state"] as? String,
      country = hunterResult["country"] as? String,
      subIndustry = hunterResult["subIndustry"] as? String,
      twitterHandle = hunterResult["twitter_handle"] as? String,
      crunchbaseHandle = hunterResult["crunchbase_handle"] as? String,
      tags = (hunterResult["tags"] as? List<*>)?.mapNotNull { it as? String },
      raised = hunterResult["raised"] as? Long,
    )
  }

  internal fun enrichCompany(request: CompanyEnrichmentRequest): Map<String, Any?> {
    val compRef = BackendBootstrap.remoteDatabase.collection("companies").document(request.companyId)
    val snap = compRef.get().get()
    val existingData = if (snap.exists()) snap.data ?: emptyMap() else emptyMap()
    val updates = buildCompanyUpdates(existingData, request)

    if (updates.isNotEmpty()) {
      val now = Timestamp.now()
      updates["updatedAt"] = now
      updates["lastEnrichedAt"] = now
      updates["lastHunterEnrichedAt"] = now
      compRef.set(updates, SetOptions.merge()).get()
    }

    val finalDoc = compRef.get().get().data ?: updates
    return mapOf(
      "status" to "SUCCESS",
      "companyId" to request.companyId,
      "updated" to updates.isNotEmpty(),
      "company" to finalDoc,
    )
  }

  private fun buildCompanyUpdates(
    existingData: Map<String, Any?>,
    request: CompanyEnrichmentRequest,
  ): MutableMap<String, Any?> {
    val updates = mutableMapOf<String, Any?>()
    if (!existingData.containsKey("companyId")) updates["companyId"] = request.companyId
    if (!existingData.containsKey("name") || existingData["name"] == null) updates["name"] = request.companyName

    putIfBlank(existingData, updates, "linkedinUrl", request.linkedinUrl)
    putIfBlank(existingData, updates, "twitterUrl", request.twitterHandle?.let { "https://twitter.com/$it" })
    putIfBlank(
      existingData,
      updates,
      "crunchbaseUrl",
      request.crunchbaseHandle?.let { "https://www.crunchbase.com/organization/$it" },
    )

    val normalizedSector = CompanySectorNormalizer.normalize(
      companyId = request.companyId,
      industryOrSector = request.industry,
      companyName = request.companyName,
    ).name
    if (existingData["sector"] != normalizedSector) updates["sector"] = normalizedSector

    putIfBlank(existingData, updates, "subIndustry", request.subIndustry)
    putIfBlank(existingData, updates, "hunterIoId", request.hunterIoId)
    putIfBlank(existingData, updates, "description", request.description)
    if (request.foundedYear != null && !existingData.containsKey(
        "foundedYear",
      )
    ) {
      updates["foundedYear"] = request.foundedYear
    }
    putIfBlank(existingData, updates, "companyType", request.companyType)
    putIfBlank(existingData, updates, "employees", request.employees)
    if (request.employeesCount != null && !existingData.containsKey("employeesCount")) {
      updates["employeesCount"] = request.employeesCount
    }
    putIfBlank(existingData, updates, "location", request.location)
    putIfBlank(existingData, updates, "city", request.city)
    putIfBlank(existingData, updates, "state", request.state)
    putIfBlank(existingData, updates, "country", request.country)

    mergeMetadataUpdates(existingData, updates, request)
    mergeLogoUpdates(existingData, updates, request.logoUrl)
    return updates
  }

  private fun putIfBlank(
    existingData: Map<String, Any?>,
    updates: MutableMap<String, Any?>,
    key: String,
    value: String?,
  ) {
    if (value != null && (existingData[key] as? String).isNullOrBlank()) {
      updates[key] = value
    }
  }

  private fun mergeMetadataUpdates(
    existingData: Map<String, Any?>,
    updates: MutableMap<String, Any?>,
    request: CompanyEnrichmentRequest,
  ) {
    val hasMetaUpdates = request.industry != null || !request.tags.isNullOrEmpty() || request.raised != null
    if (!hasMetaUpdates) return
    val existingMeta = (existingData["metadata"] as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()
    if (request.industry != null) existingMeta["hunterIndustry"] = request.industry
    if (!request.tags.isNullOrEmpty()) existingMeta["hunterTags"] = request.tags
    if (request.raised != null) existingMeta["hunterRaised"] = request.raised
    updates["metadata"] = existingMeta
  }

  private fun mergeLogoUpdates(
    existingData: Map<String, Any?>,
    updates: MutableMap<String, Any?>,
    logoUrl: String?,
  ) {
    if (logoUrl == null || !(existingData["logoUrl"] as? String).isNullOrBlank()) return
    val nowTimestamp = Timestamp.now()
    updates["logoUrl"] = logoUrl
    updates["logoFetchedAt"] = nowTimestamp
    val existingLogo = (existingData["logo"] as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()
    if ((existingLogo["url"] as? String).isNullOrBlank()) {
      existingLogo["url"] = logoUrl
      if (!existingLogo.containsKey("format")) existingLogo["format"] = "UNKNOWN"
      if (!existingLogo.containsKey("height")) existingLogo["height"] = 0
      if (!existingLogo.containsKey("width")) existingLogo["width"] = 0
      if (!existingLogo.containsKey("fetchedAt")) existingLogo["fetchedAt"] = nowTimestamp.toString()
      updates["logo"] = existingLogo
    }
  }

  internal data class CompanyEnrichmentRequest(
    internal val companyId: String,
    internal val companyName: String,
    internal val linkedinUrl: String? = null,
    internal val industry: String? = null,
    internal val logoUrl: String? = null,
    internal val hunterIoId: String? = null,
    internal val description: String? = null,
    internal val foundedYear: Int? = null,
    internal val companyType: String? = null,
    internal val employees: String? = null,
    internal val employeesCount: Int? = null,
    internal val location: String? = null,
    internal val city: String? = null,
    internal val state: String? = null,
    internal val country: String? = null,
    internal val subIndustry: String? = null,
    internal val twitterHandle: String? = null,
    internal val crunchbaseHandle: String? = null,
    internal val tags: List<String>? = null,
    internal val raised: Long? = null,
  )

  private class BatchEnrichState {
    internal var enriched: Int = 0
    internal var skipped: Int = 0
    internal var errors: Int = 0
    internal var creditsUsed: Int = 0
    internal val errorDetails: MutableList<String> = mutableListOf()

    internal fun recordError(companyId: String, error: Throwable) {
      errors++
      errorDetails.add("$companyId: ${error.message}")
    }
  }
}
