package dev.fnc314.aijobtracker.backend.skills.search.remoteok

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
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Deterministic RemoteOK public JSON feed search and detail skill provider.
 */
public object RemoteOkSearchSkill {
  private const val SALARY_THOUSANDS_DIVISOR: Int = 1000
  private const val DATE_PREFIX_LEN: Int = 10

  /**
   * Lazy singleton [PortalSkillDescriptor] backed by the default [SkillHttpClientFactory] client.
   */
  public val descriptor: PortalSkillDescriptor by lazy { createDescriptor() }

  /**
   * Builds a [PortalSkillDescriptor] using [httpClient] for RemoteOK API feed requests.
   *
   * @param httpClient Ktor [HttpClient] instance.
   * @return Configured [PortalSkillDescriptor] for [SkillId.Search.REMOTEOK].
   */
  public fun createDescriptor(httpClient: HttpClient = SkillHttpClientFactory.create()): PortalSkillDescriptor =
    PortalSkillDescriptor(
      id = SkillId.Search.REMOTEOK,
      description = "Search remote engineering jobs with salary ranges via RemoteOK API",
      sentinelQuery = "engineer",
      retryWord = "software",
      supportsDetail = true,
      searchProvider = PortalSearchProvider { query -> search(httpClient, query) },
      detailProvider = PortalDetailProvider { target, id -> detail(httpClient, target, id) },
    )

  private suspend fun search(client: HttpClient, query: PortalSearchQuery): PortalSearchResponseRecord {
    val rawArray = fetchFeedObjects(client)
    val queryLower = query.query.trim().lowercase()
    val locLower = query.location.trim().lowercase()

    val matching = rawArray.mapNotNull { obj ->
      toPostingOrNull(obj, queryLower, locLower)
    }
    val limited = matching.take(query.limit.coerceAtLeast(1))
    return PortalSearchResponseRecord(
      meta = PortalSearchMetaRecord(
        skillId = SkillId.Search.REMOTEOK,
        query = query.query,
        location = query.location,
        pagination = PaginationMetaRecord(
          page = query.page,
          count = limited.size,
          total = matching.size,
        ),
      ),
      results = limited,
    )
  }

  private suspend fun detail(
    client: HttpClient,
    target: String,
    id: String?,
  ): PortalDetailResponseRecord {
    val lookupKey = (id?.takeIf { it.isNotBlank() } ?: target.trim().trimEnd('/').substringAfterLast('/')).lowercase()
    val objects = fetchFeedObjects(client)
    val match = objects.firstOrNull { obj ->
      obj.str("id").lowercase() == lookupKey ||
        obj.str("slug").lowercase() == lookupKey ||
        obj.str("url").lowercase().endsWith("/$lookupKey")
    } ?: error("RemoteOK job '$lookupKey' not found in live feed")

    val posting = toPostingOrNull(match, queryLower = "", locLower = "")
      ?: error("Malformed RemoteOK posting '$lookupKey'")
    return PortalDetailResponseRecord(posting = posting)
  }

  private suspend fun fetchFeedObjects(client: HttpClient): List<JsonObject> {
    val resp = client.get("https://remoteok.com/api")
    if (!resp.status.isSuccess()) {
      error("RemoteOK API returned HTTP ${resp.status.value}")
    }
    val arr = SkillToolJson.parseToJsonElement(resp.bodyAsText()).jsonArray
    if (arr.size <= 1) {
      return emptyList()
    }
    return arr.drop(1).mapNotNull { it as? JsonObject }
  }

  private fun toPostingOrNull(
    obj: JsonObject,
    queryLower: String,
    locLower: String,
  ): ScrapedPostingRecord? {
    val title = obj.str("position")
    if (title.isBlank()) {
      return null
    }

    val tags = obj["tags"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
    val description = HtmlTextUtils.stripHtmlTags(obj.str("description"))
    val loc = obj.str("location").ifBlank { "Remote" }
    val matchesQuery = queryLower.isEmpty() ||
      queryLower in title.lowercase() ||
      queryLower in description.lowercase() ||
      tags.any { queryLower in it.lowercase() }
    val matchesLoc = locLower.isEmpty() || locLower in loc.lowercase() || "remote" in locLower
    if (!matchesQuery || !matchesLoc) {
      return null
    }

    val id = obj.str("id").ifBlank { obj.str("slug") }
    val rawUrl = obj.str("url").ifBlank { "https://remoteok.com/l/$id" }
    val applyUrl = obj.str("apply_url").ifBlank { rawUrl }
    val salaryMin = obj["salary_min"]?.jsonPrimitive?.intOrNull?.takeIf { it > 0 }
    val salaryMax = obj["salary_max"]?.jsonPrimitive?.intOrNull?.takeIf { it > 0 }
    val salaryBand = formatSalary(salaryMin, salaryMax)

    return ScrapedPostingRecord(
      id = id.ifBlank { rawUrl.hashCode().toString() },
      source = PostingSourceRecord(
        portal = SkillId.Search.REMOTEOK.slug,
        channel = SkillId.Search.REMOTEOK.channel.wireKey,
      ),
      company = PostingCompanyRecord(name = obj.str("company")),
      role = PostingRoleRecord(title = title),
      location = PostingLocationRecord(raw = loc, workMode = "REMOTE"),
      links = PostingLinksRecord(
        source = rawUrl,
        normalized = HtmlTextUtils.normalizeUrl(rawUrl),
        canonicalApply = applyUrl,
      ),
      dates = PostingDatesRecord(posted = obj.str("date").take(DATE_PREFIX_LEN)),
      description = description,
      skills = tags,
      compensation = salaryBand?.let { PostingCompensationRecord(rawText = it) },
    )
  }

  private fun formatSalary(min: Int?, max: Int?): String? {
    val minStr = min?.let { "$${it / SALARY_THOUSANDS_DIVISOR}k" }.orEmpty()
    val maxStr = max?.let { "$${it / SALARY_THOUSANDS_DIVISOR}k" }.orEmpty()
    return when {
      minStr.isNotEmpty() && maxStr.isNotEmpty() -> "$minStr-$maxStr"
      minStr.isNotEmpty() -> minStr
      maxStr.isNotEmpty() -> maxStr
      else -> null
    }
  }

  private fun JsonObject.str(key: String): String = this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
}
