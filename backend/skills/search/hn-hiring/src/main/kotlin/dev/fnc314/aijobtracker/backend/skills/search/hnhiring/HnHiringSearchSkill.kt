package dev.fnc314.aijobtracker.backend.skills.search.hnhiring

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
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Deterministic Hacker News "Ask HN: Who is hiring?" search and item detail skill provider via
 * Algolia HN API (`hn.algolia.com/api/v1/`).
 */
public object HnHiringSearchSkill {
  private const val HITS_PER_PAGE: Int = 50
  private const val HEADER_FALLBACK_LENGTH: Int = 80
  private const val DATE_PREFIX_LEN: Int = 10
  private val itemIdRegex = Regex("(?:id=)?(\\d+)")

  /**
   * Lazy singleton [PortalSkillDescriptor] backed by the default [SkillHttpClientFactory] client.
   */
  public val descriptor: PortalSkillDescriptor by lazy { createDescriptor() }

  /**
   * Builds a [PortalSkillDescriptor] using [httpClient] for Algolia HN search requests.
   *
   * @param httpClient Ktor [HttpClient] instance.
   * @return Configured [PortalSkillDescriptor] for [SkillId.Search.HN_HIRING].
   */
  public fun createDescriptor(
    httpClient: HttpClient = SkillHttpClientFactory.create(),
  ): PortalSkillDescriptor =
    PortalSkillDescriptor(
      id = SkillId.Search.HN_HIRING,
      description = "Search monthly Hacker News Who is Hiring threads via Algolia API",
      sentinelQuery = "Android",
      retryWord = "engineer",
      supportsDetail = true,
      searchProvider = PortalSearchProvider { query -> search(httpClient, query) },
      detailProvider = PortalDetailProvider { target, id -> detail(httpClient, target, id) },
    )

  private suspend fun search(
    client: HttpClient,
    query: PortalSearchQuery,
  ): PortalSearchResponseRecord {
    val storyId = fetchLatestHiringStoryId(client) ?: return emptyResponse(query)
    val searchText = query.query.trim().ifBlank { "Android" }
    val encodedQuery = URLEncoder.encode(searchText, StandardCharsets.UTF_8)
    val commentsResp = client.get(
      "https://hn.algolia.com/api/v1/search?tags=comment,story_$storyId&query=$encodedQuery&hitsPerPage=$HITS_PER_PAGE",
    )
    if (!commentsResp.status.isSuccess()) {
      error("Algolia HN comment search returned HTTP ${commentsResp.status.value}")
    }

    val hits = SkillToolJson.parseToJsonElement(commentsResp.bodyAsText())
      .jsonObject["hits"]?.jsonArray ?: return emptyResponse(query)
    val locationLower = query.location.trim().lowercase()
    val allResults = hits.mapNotNull { el ->
      parseHitOrNull(el.jsonObject, searchText, locationLower)
    }
    val limited = allResults.take(query.limit.coerceAtLeast(1))

    return PortalSearchResponseRecord(
      meta = PortalSearchMetaRecord(
        skillId = SkillId.Search.HN_HIRING,
        query = searchText,
        location = query.location,
        targetsSearched = listOf("story_$storyId"),
        pagination = PaginationMetaRecord(
          page = query.page,
          count = limited.size,
          total = allResults.size,
        ),
      ),
      results = limited,
    )
  }

  private suspend fun fetchLatestHiringStoryId(client: HttpClient): String? {
    val resp = client.get(
      "https://hn.algolia.com/api/v1/search_by_date?tags=story,author_whoishiring&hitsPerPage=10",
    )
    if (!resp.status.isSuccess()) return null
    val hits = SkillToolJson.parseToJsonElement(resp.bodyAsText()).jsonObject["hits"]?.jsonArray ?: return null
    val story = hits.map { it.jsonObject }.firstOrNull { obj ->
      val title = obj.str("title").lowercase()
      "who is hiring" in title && "wants to be hired" !in title
    } ?: return null
    return story.str("objectID").takeIf { it.isNotBlank() }
  }

  private fun parseHitOrNull(
    hit: JsonObject,
    defaultRole: String,
    locationLower: String,
  ): ScrapedPostingRecord? {
    val objectId = hit.str("objectID")
    if (objectId.isBlank()) return null

    val author = hit.str("author").ifBlank { "HN Poster" }
    val cleanText = HtmlTextUtils.stripHtmlTags(hit.str("comment_text"))
    val lines = cleanText.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
    val header = lines.firstOrNull() ?: cleanText.take(HEADER_FALLBACK_LENGTH)
    val parts = header.split("|").map { it.trim() }

    val company = parts.getOrNull(0).orEmpty().ifBlank { author }
    val role = parts.getOrNull(1).orEmpty().ifBlank { defaultRole }
    val loc = parts.getOrNull(2).orEmpty().ifBlank { "Remote" }

    val locationMatches = locationLower.isEmpty() ||
      locationLower in loc.lowercase() ||
      locationLower in cleanText.lowercase()
    if (!locationMatches) return null

    val url = "https://news.ycombinator.com/item?id=$objectId"
    return ScrapedPostingRecord(
      id = objectId,
      source = PostingSourceRecord(
        portal = SkillId.Search.HN_HIRING.slug,
        channel = SkillId.Search.HN_HIRING.channel.wireKey,
      ),
      company = PostingCompanyRecord(name = company),
      role = PostingRoleRecord(title = role),
      location = PostingLocationRecord(raw = loc),
      links = PostingLinksRecord(source = url, normalized = url, canonicalApply = url),
      dates = PostingDatesRecord(posted = hit.str("created_at").take(DATE_PREFIX_LEN)),
      description = cleanText,
    )
  }

  private suspend fun detail(
    client: HttpClient,
    target: String,
    id: String?,
  ): PortalDetailResponseRecord {
    val rawId = id?.trim()?.takeIf { it.isNotEmpty() } ?: target.trim()
    val numericId = itemIdRegex.findAll(rawId).lastOrNull()?.groupValues?.get(1)
      ?: error("Could not extract numeric HN item ID from '$rawId'")

    val resp = client.get("https://hn.algolia.com/api/v1/items/$numericId")
    if (!resp.status.isSuccess()) {
      error("Algolia HN item '$numericId' returned HTTP ${resp.status.value}")
    }
    val item = SkillToolJson.parseToJsonElement(resp.bodyAsText()).jsonObject
    val cleanText = HtmlTextUtils.stripHtmlTags(item.str("text"))
    val lines = cleanText.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
    val parts = lines.firstOrNull().orEmpty().split("|").map { it.trim() }
    val company = parts.getOrNull(0).orEmpty().ifBlank { item.str("author").ifBlank { "HN Poster" } }
    val role = parts.getOrNull(1).orEmpty().ifBlank { "Engineering Role" }
    val loc = parts.getOrNull(2).orEmpty().ifBlank { "Remote" }
    val url = "https://news.ycombinator.com/item?id=$numericId"

    return PortalDetailResponseRecord(
      posting = ScrapedPostingRecord(
        id = numericId,
        source = PostingSourceRecord(
          portal = SkillId.Search.HN_HIRING.slug,
          channel = SkillId.Search.HN_HIRING.channel.wireKey,
        ),
        company = PostingCompanyRecord(name = company),
        role = PostingRoleRecord(title = role),
        location = PostingLocationRecord(raw = loc),
        links = PostingLinksRecord(source = url, normalized = url, canonicalApply = url),
        dates = PostingDatesRecord(posted = item.str("created_at").take(DATE_PREFIX_LEN)),
        description = cleanText,
      ),
    )
  }

  private fun emptyResponse(query: PortalSearchQuery): PortalSearchResponseRecord =
    PortalSearchResponseRecord(
      meta = PortalSearchMetaRecord(
        skillId = SkillId.Search.HN_HIRING,
        query = query.query,
        location = query.location,
        pagination = PaginationMetaRecord(page = query.page, count = 0, total = 0),
      ),
      results = emptyList(),
    )

  private fun JsonObject.str(key: String): String =
    this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
}
