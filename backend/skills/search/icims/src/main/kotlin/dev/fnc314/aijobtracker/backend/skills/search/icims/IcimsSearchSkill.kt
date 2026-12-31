package dev.fnc314.aijobtracker.backend.skills.search.icims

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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Deterministic iCIMS enterprise careers portal search and JSON-LD detail skill provider.
 */
public object IcimsSearchSkill {
  private const val SNIPPET_WINDOW: Int = 600
  private const val MAX_FALLBACK_DESC_LEN: Int = 6000
  private const val ID_GROUP_INDEX: Int = 2
  private const val SLUG_GROUP_INDEX: Int = 3
  private const val ANCHOR_BODY_GROUP_INDEX: Int = 4

  private val knownPortals: Map<String, String> = mapOf(
    "careers-compsych.icims.com" to "ComPsych",
    "careers-shure.icims.com" to "Shure",
    "careers-stonex.icims.com" to "StoneX",
    "careers-benjaminmoore.icims.com" to "Benjamin Moore",
  )

  private val rowSplitRegex = Regex("<div\\s+class=\"row\">", RegexOption.IGNORE_CASE)
  private val anchorRegex = Regex(
    "<a[^>]+href=\"((?:https?://[^\"]+)?/jobs/(\\d+)/([^/\"]+)/job[^\"]*)\"[^>]*>([\\s\\S]*?)</a>",
    RegexOption.IGNORE_CASE,
  )
  private val h3Regex = Regex("<h3[^>]*>([\\s\\S]*?)</h3>", RegexOption.IGNORE_CASE)
  private val h1Regex = Regex("<h1[^>]*>([\\s\\S]*?)</h1>", RegexOption.IGNORE_CASE)
  private val locFieldRegex = Regex(
    "<span[^>]*class=\"[^\"]*field-label[^\"]*\"[^>]*>\\s*Location\\s*</span>\\s*<span[^>]*>([\\s\\S]*?)</span>",
    RegexOption.IGNORE_CASE,
  )
  private val remoteYesRegex = Regex(
    "<dt[^>]*>\\s*Remote\\s*</dt>\\s*<dd[^>]*>[\\s\\S]*?\\bYes\\b",
    RegexOption.IGNORE_CASE,
  )
  private val scheduleRemoteRegex = Regex(
    "<dt[^>]*>\\s*Schedule Type\\s*</dt>\\s*<dd[^>]*>[\\s\\S]*?\\bRemote\\b",
    RegexOption.IGNORE_CASE,
  )
  private val ldJsonRegex = Regex(
    "<script[^>]*type=\"application/ld\\+json\"[^>]*>([\\s\\S]*?)</script>",
    RegexOption.IGNORE_CASE,
  )
  private val contentDivRegex = Regex(
    "<div[^>]*class=\"[^\"]*iCIMS_JobContent[^\"]*\"[^>]*>([\\s\\S]*?)</div>\\s*</div>",
    RegexOption.IGNORE_CASE,
  )
  private val urlJobIdRegex = Regex("/jobs/(\\d+)/")

  /**
   * Default live iCIMS portal hostnames queried when `--target` is omitted.
   */
  public val DEFAULT_PORTALS: List<String> = knownPortals.keys.toList()

  /**
   * Lazy singleton [PortalSkillDescriptor] backed by the default [SkillHttpClientFactory] client.
   */
  public val descriptor: PortalSkillDescriptor by lazy { createDescriptor() }

  /**
   * Builds a [PortalSkillDescriptor] using [httpClient] for iCIMS iframe search and detail requests.
   *
   * @param httpClient Ktor [HttpClient] instance.
   * @return Configured [PortalSkillDescriptor] for [SkillId.Search.ICIMS].
   */
  public fun createDescriptor(httpClient: HttpClient = SkillHttpClientFactory.create()): PortalSkillDescriptor =
    PortalSkillDescriptor(
      id = SkillId.Search.ICIMS,
      description = "Search enterprise career portals powered by iCIMS ATS",
      defaultTargets = DEFAULT_PORTALS,
      sentinelQuery = "Mobile",
      retryWord = "engineer",
      supportsDetail = true,
      searchProvider = PortalSearchProvider { query -> search(httpClient, query) },
      detailProvider = PortalDetailProvider { target, id -> detail(httpClient, target, id) },
    )

  private suspend fun search(client: HttpClient, query: PortalSearchQuery): PortalSearchResponseRecord =
    coroutineScope {
      val portals = query.targets.ifEmpty { DEFAULT_PORTALS }
      val keyword = query.query.trim().ifBlank { "Android" }
      val locationLower = query.location.trim().lowercase()

      val groups = portals.map { host ->
        async { fetchPortalJobs(client, host.trim(), keyword, locationLower) }
      }.awaitAll()

      val total = groups.sumOf { it.size }
      val limited = HtmlTextUtils.interleaveResults(groups, query.limit.coerceAtLeast(1))
      PortalSearchResponseRecord(
        meta = PortalSearchMetaRecord(
          skillId = SkillId.Search.ICIMS,
          query = keyword,
          location = query.location,
          targetsSearched = portals,
          pagination = PaginationMetaRecord(page = query.page, count = limited.size, total = total),
        ),
        results = limited,
      )
    }

  private suspend fun fetchPortalJobs(
    client: HttpClient,
    portalHost: String,
    keyword: String,
    locationLower: String,
  ): List<ScrapedPostingRecord> {
    val encoded = URLEncoder.encode(keyword, StandardCharsets.UTF_8)
    val url = "https://$portalHost/jobs/search?ss=1&searchKeyword=$encoded&in_iframe=1"
    val resp = runCatching { client.get(url) }.getOrNull() ?: return emptyList()
    if (!resp.status.isSuccess()) {
      return emptyList()
    }
    val html = resp.bodyAsText()
    val rowBlocks = rowSplitRegex.split(html).drop(1)

    val parsedFromRows = rowBlocks.mapNotNull { block -> parseIcimsRow(block, portalHost) }
    val candidates = if (parsedFromRows.isNotEmpty()) {
      parsedFromRows
    } else {
      anchorRegex.findAll(html).mapNotNull { match ->
        val start = maxOf(0, match.range.first - SNIPPET_WINDOW)
        val end = minOf(html.length, match.range.last + 1 + SNIPPET_WINDOW)
        parseIcimsRow(html.substring(start, end), portalHost)
      }.toList()
    }

    val seenIds = LinkedHashSet<String>()
    return candidates
      .filter { posting -> seenIds.add(posting.id) }
      .filter { posting -> locationLower.isEmpty() || locationLower in posting.location.raw.lowercase() }
  }

  private fun parseIcimsRow(block: String, portalHost: String): ScrapedPostingRecord? {
    val anchor = anchorRegex.find(block) ?: return null
    val id = anchor.groupValues[ID_GROUP_INDEX]
    val slug = anchor.groupValues[SLUG_GROUP_INDEX]
    val innerAnchor = anchor.groupValues[ANCHOR_BODY_GROUP_INDEX]

    val h3Title = h3Regex.find(innerAnchor)?.groupValues?.get(1)?.let { HtmlTextUtils.stripHtmlTags(it) }.orEmpty()
    val title = h3Title.ifBlank { slugToTitle(slug) }
    if (title.isBlank()) {
      return null
    }

    val rawLoc = locFieldRegex.find(block)?.groupValues?.get(1)
      ?.let { HtmlTextUtils.stripHtmlTags(it).replace(Regex("-+$"), "").trim() }
      .orEmpty()
    val isRemote = remoteYesRegex.containsMatchIn(block) || scheduleRemoteRegex.containsMatchIn(block)
    val loc = formatLocation(rawLoc, isRemote)
    val canonicalUrl = "https://$portalHost/jobs/$id/$slug/job"

    return ScrapedPostingRecord(
      id = id,
      source = PostingSourceRecord(
        portal = SkillId.Search.ICIMS.slug,
        channel = SkillId.Search.ICIMS.channel.wireKey,
        board = portalHost,
      ),
      company = PostingCompanyRecord(name = resolveCompanyName(portalHost)),
      role = PostingRoleRecord(title = title),
      location = PostingLocationRecord(
        raw = loc,
        workMode = if (isRemote) {
          "REMOTE"
        } else {
          ""
        },
      ),
      links = PostingLinksRecord(source = canonicalUrl, normalized = canonicalUrl, canonicalApply = canonicalUrl),
    )
  }

  private suspend fun detail(
    client: HttpClient,
    target: String,
    id: String?,
  ): PortalDetailResponseRecord {
    val (detailUrl, portalHost, jobId) = resolveDetailUrl(target, id)
    val resp = client.get(detailUrl)
    if (!resp.status.isSuccess()) {
      error("iCIMS detail lookup returned HTTP ${resp.status.value}")
    }
    val html = resp.bodyAsText()
    val ldJson = extractLdJobPosting(html)

    val title = ldJson?.str("title")?.takeIf { it.isNotBlank() }
      ?: h1Regex.find(html)?.groupValues?.get(1)?.let(HtmlTextUtils::stripHtmlTags)?.takeIf { it.isNotBlank() }
      ?: "Job #$jobId"
    val company = ldJson?.get("hiringOrganization")?.jsonObject?.str("name")?.takeIf { it.isNotBlank() }
      ?: resolveCompanyName(portalHost)
    val location = ldJson?.get("jobLocation")?.let(::formatJobLocation) ?: "See Posting"
    val description = ldJson?.str("description")?.takeIf { it.isNotBlank() }?.let(HtmlTextUtils::stripHtmlTags)
      ?: contentDivRegex.find(html)?.groupValues?.get(1)?.let(HtmlTextUtils::stripHtmlTags)
      ?: HtmlTextUtils.stripHtmlTags(html).take(MAX_FALLBACK_DESC_LEN)

    val cleanUrl = detailUrl.replace(Regex("[?&]in_iframe=1"), "")
    return PortalDetailResponseRecord(
      posting = ScrapedPostingRecord(
        id = jobId,
        source = PostingSourceRecord(
          portal = SkillId.Search.ICIMS.slug,
          channel = SkillId.Search.ICIMS.channel.wireKey,
          board = portalHost,
        ),
        company = PostingCompanyRecord(name = company),
        role = PostingRoleRecord(title = title),
        location = PostingLocationRecord(raw = location),
        links = PostingLinksRecord(source = cleanUrl, normalized = cleanUrl, canonicalApply = cleanUrl),
        dates = PostingDatesRecord(
          posted = ldJson?.str("datePosted").orEmpty(),
          deadline = ldJson?.str("validThrough").orEmpty(),
        ),
        description = description,
      ),
      employment = PostingEmploymentRecord(type = ldJson?.str("employmentType").orEmpty()),
    )
  }

  private fun resolveDetailUrl(target: String, id: String?): Triple<String, String, String> {
    val trimmed = target.trim()
    if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
      val uri = URI.create(trimmed)
      val host = uri.host.orEmpty()
      val jobId = urlJobIdRegex.find(uri.rawPath.orEmpty())?.groupValues?.get(1) ?: id.orEmpty()
      val separator = if ('?' in trimmed) {
        "&"
      } else {
        "?"
      }
      val url = if ("in_iframe=" in trimmed) {
        trimmed
      } else {
        "${trimmed}${separator}in_iframe=1"
      }
      return Triple(url, host, jobId)
    }
    val jobId = id?.trim()?.takeIf { it.isNotEmpty() }
      ?: error("iCIMS detail requires either a full job URL or portal host + id.")
    val encodedId = URLEncoder.encode(jobId, StandardCharsets.UTF_8)
    return Triple("https://$trimmed/jobs/$encodedId/job?in_iframe=1", trimmed, jobId)
  }

  private fun extractLdJobPosting(html: String): JsonObject? {
    for (match in ldJsonRegex.findAll(html)) {
      val parsed = runCatching { SkillToolJson.parseToJsonElement(match.groupValues[1]) }.getOrNull()
        ?: continue
      val items = when (parsed) {
        is JsonArray -> parsed.mapNotNull { it as? JsonObject }
        is JsonObject -> listOf(parsed)
        else -> emptyList()
      }
      val found = items.firstOrNull { it.str("@type") == "JobPosting" || it.str("title").isNotBlank() }
      if (found != null) {
        return found
      }
    }
    return null
  }

  private fun formatJobLocation(locElement: JsonElement): String {
    val objects = when (locElement) {
      is JsonArray -> locElement.mapNotNull { it as? JsonObject }
      is JsonObject -> listOf(locElement)
      else -> emptyList()
    }
    val joined = objects.mapNotNull { item ->
      val addr = (item["address"] as? JsonObject) ?: item
      val pieces = listOf(addr.str("addressLocality"), addr.str("addressRegion"), addr.str("addressCountry"))
        .filter { it.isNotBlank() && it != "UNAVAILABLE" }
      pieces.takeIf { it.isNotEmpty() }?.joinToString(", ")
    }.joinToString(" | ")
    return joined.ifBlank { "See Posting" }
  }

  private fun formatLocation(rawLocation: String, isRemote: Boolean): String {
    val base = rawLocation.ifBlank { "See Posting" }
    if (!isRemote) {
      return base
    }
    return when {
      rawLocation.isBlank() -> "Remote"
      rawLocation.equals("US", ignoreCase = true) -> "$rawLocation (Remote)"
      "remote" !in rawLocation.lowercase() -> "$rawLocation (Remote)"
      else -> rawLocation
    }
  }

  private fun slugToTitle(slug: String): String = slug.replace('-', ' ')
    .split(' ')
    .filter { it.isNotBlank() }
    .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }

  /**
   * Resolves a human-readable company name from an iCIMS portal hostname.
   *
   * @param portalHost iCIMS careers hostname (e.g. `"careers-compsych.icims.com"`).
   * @return Display company name.
   */
  public fun resolveCompanyName(portalHost: String): String {
    val lower = portalHost.trim().lowercase()
    knownPortals[lower]?.let { return it }
    return lower
      .removePrefix("careers-")
      .removeSuffix(".icims.com")
      .split('-', '_', '.')
      .filter { it.isNotBlank() }
      .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
  }

  private fun JsonObject.str(key: String): String = this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
}
