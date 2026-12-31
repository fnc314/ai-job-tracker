package dev.fnc314.aijobtracker.backend.skills.search.lever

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
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Deterministic Lever ATS posting search and detail skill provider (`api.lever.co/v0/postings`).
 */
public object LeverSearchSkill {
  private const val DATE_PREFIX_LEN: Int = 10
  private val leverUrlRegex = Regex("jobs\\.lever\\.co/([^/]+)/([^/?#]+)", RegexOption.IGNORE_CASE)

  /**
   * Default Lever company site slugs queried when `--target` / `-b` is omitted.
   */
  public val DEFAULT_SITES: List<String> = listOf(
    "spotify",
    "palantir",
    "affirm",
    "twitch",
    "plaid",
    "benchling",
    "eventbrite",
  )

  /**
   * Lazy singleton [PortalSkillDescriptor] backed by the default [SkillHttpClientFactory] client.
   */
  public val descriptor: PortalSkillDescriptor by lazy { createDescriptor() }

  /**
   * Builds a [PortalSkillDescriptor] using [httpClient] for Lever postings requests.
   *
   * @param httpClient Ktor [HttpClient] instance.
   * @return Configured [PortalSkillDescriptor] for [SkillId.Search.LEVER].
   */
  public fun createDescriptor(httpClient: HttpClient = SkillHttpClientFactory.create()): PortalSkillDescriptor =
    PortalSkillDescriptor(
      id = SkillId.Search.LEVER,
      description = "Search company career boards hosted on Lever ATS",
      defaultTargets = DEFAULT_SITES,
      sentinelQuery = "engineer",
      retryWord = "software",
      supportsDetail = true,
      searchProvider = PortalSearchProvider { query -> search(httpClient, query) },
      detailProvider = PortalDetailProvider { target, id -> detail(httpClient, target, id) },
    )

  private suspend fun search(client: HttpClient, query: PortalSearchQuery): PortalSearchResponseRecord =
    coroutineScope {
      val sites = query.targets.ifEmpty { DEFAULT_SITES }
      val cutoffMs = query.jobAgeDays?.takeIf { it > 0 }
        ?.let { Instant.now().minus(it.toLong(), ChronoUnit.DAYS).toEpochMilli() }
      val groups = sites.map { site ->
        async { fetchSiteJobs(client, site.trim(), query, cutoffMs) }
      }.awaitAll()

      val total = groups.sumOf { it.size }
      val limited = HtmlTextUtils.interleaveResults(groups, query.limit.coerceAtLeast(1))
      PortalSearchResponseRecord(
        meta = PortalSearchMetaRecord(
          skillId = SkillId.Search.LEVER,
          query = query.query,
          location = query.location,
          targetsSearched = sites,
          pagination = PaginationMetaRecord(page = query.page, count = limited.size, total = total),
        ),
        results = limited,
      )
    }

  private suspend fun fetchSiteJobs(
    client: HttpClient,
    site: String,
    query: PortalSearchQuery,
    cutoffMs: Long?,
  ): List<ScrapedPostingRecord> {
    val encoded = URLEncoder.encode(site, StandardCharsets.UTF_8)
    val resp = runCatching {
      client.get("https://api.lever.co/v0/postings/$encoded?mode=json")
    }.getOrNull() ?: return emptyList()
    if (!resp.status.isSuccess()) {
      return emptyList()
    }

    val array = runCatching { SkillToolJson.parseToJsonElement(resp.bodyAsText()).jsonArray }.getOrNull()
      ?: return emptyList()
    val queryLower = query.query.trim().lowercase()
    val locLower = query.location.trim().lowercase()

    return array.mapNotNull { el ->
      toPostingOrNull(el.jsonObject, site, queryLower, locLower, cutoffMs)
    }
  }

  private fun toPostingOrNull(
    obj: JsonObject,
    site: String,
    queryLower: String,
    locLower: String,
    cutoffMs: Long?,
  ): ScrapedPostingRecord? {
    val title = obj.str("text")
    if (title.isBlank()) {
      return null
    }

    val createdMs = obj["createdAt"]?.jsonPrimitive?.longOrNull
    if (cutoffMs != null && createdMs != null && createdMs < cutoffMs) {
      return null
    }

    val cats = obj["categories"]?.jsonObject
    val team = cats?.str("team").orEmpty()
    val loc = cats?.str("location").orEmpty().ifBlank { obj.str("workplaceType").ifBlank { "Unspecified / Remote" } }

    val queryMatch = queryLower.isEmpty() ||
      queryLower in title.lowercase() ||
      queryLower in team.lowercase() ||
      queryLower in loc.lowercase()
    val locMatch = locLower.isEmpty() || locLower in loc.lowercase()
    if (!queryMatch || !locMatch) {
      return null
    }

    val id = obj.str("id")
    val hostedUrl = obj.str("hostedUrl")
    val applyUrl = obj.str("applyUrl").ifBlank { hostedUrl }
    val postedDate = createdMs?.let { Instant.ofEpochMilli(it).toString().take(DATE_PREFIX_LEN) }.orEmpty()
    val rawDesc = obj.str("descriptionPlain").ifBlank { HtmlTextUtils.stripHtmlTags(obj.str("description")) }
    val addDesc = obj.str("additionalPlain").ifBlank { HtmlTextUtils.stripHtmlTags(obj.str("additional")) }
    val combinedDesc = if (addDesc.isNotBlank()) {
      "$rawDesc\n\n--- Additional Info ---\n$addDesc"
    } else {
      rawDesc
    }

    return ScrapedPostingRecord(
      id = id.ifBlank { hostedUrl.hashCode().toString() },
      source = PostingSourceRecord(
        portal = SkillId.Search.LEVER.slug,
        channel = SkillId.Search.LEVER.channel.wireKey,
        board = site,
      ),
      company = PostingCompanyRecord(name = site.replaceFirstChar { it.uppercase() }),
      role = PostingRoleRecord(title = title),
      location = PostingLocationRecord(raw = loc),
      links = PostingLinksRecord(
        source = hostedUrl,
        normalized = HtmlTextUtils.normalizeUrl(hostedUrl),
        canonicalApply = applyUrl,
      ),
      dates = PostingDatesRecord(posted = postedDate),
      description = combinedDesc.trim(),
    )
  }

  private suspend fun detail(
    client: HttpClient,
    target: String,
    id: String?,
  ): PortalDetailResponseRecord {
    val (site, postingId) = resolveSiteAndId(target, id)
    val encodedSite = URLEncoder.encode(site, StandardCharsets.UTF_8)
    val encodedId = URLEncoder.encode(postingId, StandardCharsets.UTF_8)
    val resp = client.get("https://api.lever.co/v0/postings/$encodedSite/$encodedId")
    if (!resp.status.isSuccess()) {
      error("Lever posting '$postingId' on site '$site' returned HTTP ${resp.status.value}")
    }
    val obj = SkillToolJson.parseToJsonElement(resp.bodyAsText()).jsonObject
    val posting = toPostingOrNull(obj, site, queryLower = "", locLower = "", cutoffMs = null)
      ?: error("Malformed Lever posting payload '$postingId'")
    val cats = obj["categories"]?.jsonObject
    return PortalDetailResponseRecord(
      posting = posting,
      employment = PostingEmploymentRecord(
        type = cats?.str("commitment").orEmpty(),
        department = cats?.str("department").orEmpty().ifBlank { cats?.str("team").orEmpty() },
      ),
    )
  }

  private fun resolveSiteAndId(target: String, id: String?): Pair<String, String> {
    val match = leverUrlRegex.find(target.trim())
    if (match != null) {
      return match.groupValues[1] to match.groupValues[2]
    }
    val postingId = id?.trim()?.takeIf { it.isNotEmpty() }
      ?: error("Lever detail requires site + postingId or a jobs.lever.co URL.")
    return target.trim() to postingId
  }

  private fun JsonObject.str(key: String): String = this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
}
