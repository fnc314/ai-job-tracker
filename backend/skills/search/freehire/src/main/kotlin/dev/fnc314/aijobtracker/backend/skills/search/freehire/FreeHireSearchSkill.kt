package dev.fnc314.aijobtracker.backend.skills.search.freehire

import dev.fnc314.aijobtracker.backend.skills.runtime.SkillHttpClientFactory
import dev.fnc314.aijobtracker.backend.skills.search.core.HtmlTextUtils
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalDetailProvider
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchProvider
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchQuery
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSkillDescriptor
import dev.fnc314.aijobtracker.records.parser.PaginationMetaRecord
import dev.fnc314.aijobtracker.records.parser.PortalDetailResponseRecord
import dev.fnc314.aijobtracker.records.parser.PortalSearchMetaRecord
import dev.fnc314.aijobtracker.records.parser.PortalSearchResponseRecord
import dev.fnc314.aijobtracker.records.parser.PostingCompanyRecord
import dev.fnc314.aijobtracker.records.parser.PostingCompensationRecord
import dev.fnc314.aijobtracker.records.parser.PostingDatesRecord
import dev.fnc314.aijobtracker.records.parser.PostingEmploymentRecord
import dev.fnc314.aijobtracker.records.parser.PostingLinksRecord
import dev.fnc314.aijobtracker.records.parser.PostingLocationRecord
import dev.fnc314.aijobtracker.records.parser.PostingRoleRecord
import dev.fnc314.aijobtracker.records.parser.PostingSourceRecord
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import dev.fnc314.aijobtracker.records.parser.SkillId
import dev.fnc314.aijobtracker.records.parser.SkillToolJson
import dev.fnc314.aijobtracker.records.parser.wireKey
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Deterministic FreeHire REST aggregator search and detail skill provider (`/api/v1/jobs`).
 */
public object FreeHireSearchSkill {
  private const val DEFAULT_BASE_URL: String = "https://freehire.me"
  private const val MAX_AGE_SENTINEL: Int = 9999
  private const val DATE_PREFIX_LEN: Int = 10

  /**
   * Lazy singleton [PortalSkillDescriptor] backed by the default [SkillHttpClientFactory] client.
   */
  public val descriptor: PortalSkillDescriptor by lazy { createDescriptor() }

  /**
   * Builds a [PortalSkillDescriptor] using [httpClient] and optional [baseUrlOverride].
   *
   * @param httpClient Ktor [HttpClient] used for HTTP calls.
   * @param baseUrlOverride Optional API base URL override (defaults to `FREEHIRE_API_URL` or `https://freehire.me`).
   * @return Configured [PortalSkillDescriptor] for [SkillId.Search.FREEHIRE].
   */
  public fun createDescriptor(
    httpClient: HttpClient = SkillHttpClientFactory.create(),
    baseUrlOverride: String? = null,
  ): PortalSkillDescriptor {
    val base = (baseUrlOverride ?: System.getenv("FREEHIRE_API_URL"))
      ?.trim()
      ?.trimEnd('/')
      ?.ifEmpty { null }
      ?: DEFAULT_BASE_URL

    return PortalSkillDescriptor(
      id = SkillId.Search.FREEHIRE,
      description = "Search aggregated technical vacancies across ~50 ATS platforms via FreeHire API v1",
      sentinelQuery = "software engineer",
      retryWord = "developer",
      supportsDetail = true,
      searchProvider = PortalSearchProvider { query -> search(httpClient, base, query) },
      detailProvider = PortalDetailProvider { target, id -> detail(httpClient, base, target, id) },
    )
  }

  private suspend fun search(
    client: HttpClient,
    baseUrl: String,
    query: PortalSearchQuery,
  ): PortalSearchResponseRecord {
    val limit = query.limit.coerceAtLeast(1)
    val page = query.page.coerceAtLeast(1)
    val response = client.get("$baseUrl/api/v1/jobs/search") {
      header(HttpHeaders.Accept, "application/json")
      applySearchParams(query, limit, page)
    }

    if (response.status == HttpStatusCode.NotFound) {
      return emptySearchResponse(query)
    }
    if (!response.status.isSuccess()) {
      error("FreeHire API search returned HTTP ${response.status.value}")
    }

    val root = SkillToolJson.parseToJsonElement(response.bodyAsText()).jsonObject
    val dataArray = root["data"]?.jsonArray ?: return emptySearchResponse(query)
    val results = dataArray.mapNotNull { el -> toPostingOrNull(el.jsonObject) }
    val total = root["meta"]?.jsonObject?.get("total")?.jsonPrimitive?.intOrNull ?: results.size

    return PortalSearchResponseRecord(
      meta = PortalSearchMetaRecord(
        skillId = SkillId.Search.FREEHIRE,
        query = query.query,
        location = query.location,
        targetsSearched = query.targets,
        pagination = PaginationMetaRecord(page = page, count = results.size, total = total),
      ),
      results = results,
    )
  }

  private fun io.ktor.client.request.HttpRequestBuilder.applySearchParams(
    query: PortalSearchQuery,
    limit: Int,
    page: Int,
  ) {
    if (query.query.isNotBlank()) {
      parameter("q", query.query.trim())
    }
    parameter("limit", limit)
    parameter("offset", (page - 1) * limit)
    parameter("semantic_ratio", 0)
    query.jobAgeDays?.takeIf { it in 1 until MAX_AGE_SENTINEL }?.let { parameter("posted_within_days", it) }
    query.workMode?.takeIf { it.isNotBlank() }?.let { parameter("work_mode", it.trim()) }
    query.targets.firstOrNull()?.takeIf { it.isNotBlank() }?.let { parameter("company_slug", it.trim()) }
    query.regions.forEach { parameter("regions", it) }
    query.countries.forEach { parameter("countries", it) }
    query.cities.forEach { parameter("cities", it) }
    query.seniority?.takeIf { it.isNotBlank() }?.let { parameter("seniority", it.trim()) }
    query.category?.takeIf { it.isNotBlank() }?.let { parameter("category", it.trim()) }
    query.skills.forEach { parameter("skills", it) }
    query.extraFacets.forEach { (k, v) ->
      if (v.isNotBlank()) {
        parameter(k, v)
      }
    }
  }

  private suspend fun detail(
    client: HttpClient,
    baseUrl: String,
    target: String,
    id: String?,
  ): PortalDetailResponseRecord {
    val slug = extractSlug(target, id)
    val encoded = URLEncoder.encode(slug, StandardCharsets.UTF_8)
    val response = client.get("$baseUrl/api/v1/jobs/$encoded") {
      header(HttpHeaders.Accept, "application/json")
    }
    if (!response.status.isSuccess()) {
      error("FreeHire detail lookup for '$slug' returned HTTP ${response.status.value}")
    }
    val root = SkillToolJson.parseToJsonElement(response.bodyAsText()).jsonObject
    val jobObj = root["data"]?.jsonObject ?: root
    val posting = toPostingOrNull(jobObj) ?: error("Invalid FreeHire job payload for '$slug'")
    val enrich = jobObj["enrichment"]?.jsonObject
    return PortalDetailResponseRecord(
      posting = posting,
      employment = PostingEmploymentRecord(
        type = enrich?.str("employment_type").orEmpty(),
        seniority = enrich?.str("seniority").orEmpty(),
        department = enrich?.str("category").orEmpty(),
      ),
    )
  }

  private fun toPostingOrNull(obj: JsonObject): ScrapedPostingRecord? {
    val title = obj.str("title")
    if (title.isBlank()) {
      return null
    }
    val slug = obj.str("public_slug").ifBlank { obj.str("external_id") }
    val rawUrl = obj.str("url")
    val skills = obj["skills"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
    val enrich = obj["enrichment"]?.jsonObject
    val compText = buildCompensationText(enrich)
    val rawDate = obj.str("posted_at").ifBlank { obj.str("created_at") }.take(DATE_PREFIX_LEN)

    return ScrapedPostingRecord(
      id = slug.ifBlank { rawUrl.hashCode().toString() },
      source = PostingSourceRecord(
        portal = SkillId.Search.FREEHIRE.slug,
        channel = SkillId.Search.FREEHIRE.channel.wireKey,
        board = obj.str("company_slug"),
      ),
      company = PostingCompanyRecord(name = obj.str("company"), slug = obj.str("company_slug")),
      role = PostingRoleRecord(title = title),
      location = PostingLocationRecord(raw = obj.str("location"), workMode = obj.str("work_mode").uppercase()),
      links = PostingLinksRecord(
        source = rawUrl,
        normalized = HtmlTextUtils.normalizeUrl(rawUrl),
        canonicalApply = rawUrl,
      ),
      dates = PostingDatesRecord(posted = rawDate),
      description = HtmlTextUtils.stripHtmlTags(obj.str("description")),
      skills = skills,
      compensation = compText?.let { PostingCompensationRecord(rawText = it) },
    )
  }

  private fun buildCompensationText(enrich: JsonObject?): String? {
    if (enrich == null) {
      return null
    }
    val min = enrich["salary_min"]?.jsonPrimitive?.intOrNull
    val max = enrich["salary_max"]?.jsonPrimitive?.intOrNull
    val currency = enrich.str("salary_currency").ifBlank { "USD" }
    return when {
      min != null && max != null -> "$currency $min-$max"
      min != null -> "$currency $min+"
      max != null -> "$currency <=$max"
      else -> null
    }
  }

  private fun extractSlug(target: String, id: String?): String {
    val explicitId = id?.trim()?.takeIf { it.isNotEmpty() }
    if (explicitId != null) {
      return explicitId
    }
    val trimmed = target.trim().trimEnd('/')
    return trimmed.substringAfterLast('/').substringBefore('?')
  }

  private fun emptySearchResponse(query: PortalSearchQuery): PortalSearchResponseRecord = PortalSearchResponseRecord(
    meta = PortalSearchMetaRecord(
      skillId = SkillId.Search.FREEHIRE,
      query = query.query,
      location = query.location,
      targetsSearched = query.targets,
      pagination = PaginationMetaRecord(page = query.page, count = 0, total = 0),
    ),
    results = emptyList(),
  )

  private fun JsonObject.str(key: String): String = this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
}
