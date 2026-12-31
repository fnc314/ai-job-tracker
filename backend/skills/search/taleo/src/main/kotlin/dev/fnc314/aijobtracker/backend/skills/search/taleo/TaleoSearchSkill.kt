package dev.fnc314.aijobtracker.backend.skills.search.taleo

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
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Deterministic Oracle Taleo enterprise careers portal search and detail skill provider.
 */
public object TaleoSearchSkill {
  private const val DEFAULT_SECTION: String = "2"
  private const val MAX_LOC_LENGTH: Int = 120
  private const val RICH_PREFIX: String = "!*!"
  private const val USER_AGENT: String =
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

  private val portalParamRegex = Regex("""portal["']?\s*[:=]\s*["']?(\d+)""")
  private val dateRegex = Regex("""^[A-Z][a-z]{2}\s+\d{1,2},\s+\d{4}$""")
  private val ogTitleRegex = Regex("""<meta[^>]+property="og:title"[^>]+content="([^"]*)"""", RegexOption.IGNORE_CASE)
  private val multiSpaceRegex = Regex("""\s+""")
  private val urlJobParamRegex = Regex("""[?&]job=([^&]+)""")

  private val knownTenants: Map<String, TaleoTenant> = mapOf(
    "cfopitt" to TaleoTenant("cfopitt", "University of Pittsburgh", "cfopitt", "pitt_staff_external", "Pittsburgh, PA"),
    "hyatt" to TaleoTenant("hyatt", "Hyatt", "hyatt", "1", ""),
    "schneider" to TaleoTenant("schneider", "Schneider", "schneider", "1", ""),
  )

  /**
   * Default Oracle Taleo enterprise tenant keys searched when `--target` is omitted.
   */
  public val DEFAULT_TENANTS: List<String> = knownTenants.keys.toList()

  /**
   * Lazy singleton [PortalSkillDescriptor] backed by the default [SkillHttpClientFactory] client.
   */
  public val descriptor: PortalSkillDescriptor by lazy { createDescriptor() }

  /**
   * Builds a [PortalSkillDescriptor] using [httpClient] for Oracle Taleo search and detail requests.
   *
   * @param httpClient Ktor [HttpClient] instance (overridable with `MockEngine` in tests).
   * @return Configured [PortalSkillDescriptor] for [SkillId.Search.TALEO].
   */
  public fun createDescriptor(httpClient: HttpClient = SkillHttpClientFactory.create()): PortalSkillDescriptor =
    PortalSkillDescriptor(
      id = SkillId.Search.TALEO,
      description = "Search enterprise career portals hosted on Oracle Taleo",
      defaultTargets = DEFAULT_TENANTS,
      sentinelQuery = "Developer",
      retryWord = "engineer",
      supportsDetail = true,
      searchProvider = PortalSearchProvider { query -> search(httpClient, query) },
      detailProvider = PortalDetailProvider { target, id -> detail(httpClient, target, id) },
    )

  private suspend fun search(client: HttpClient, query: PortalSearchQuery): PortalSearchResponseRecord =
    coroutineScope {
      val resolvedTargets = query.targets.ifEmpty { DEFAULT_TENANTS }
      val tenants = resolvedTargets.map(::resolveTenant)
      val customBare = resolvedTargets
        .map { it.trim().lowercase() }
        .filter { ':' !in it && it !in knownTenants }
        .toSet()

      val keyword = query.query.trim().ifBlank { "Android" }
      val locFilter = query.location.trim().lowercase()
      val groups = tenants.map { tenant ->
        async {
          runCatching {
            searchTenant(client, tenant, keyword, locFilter, isBareCustom = tenant.key in customBare)
          }.getOrDefault(emptyList())
        }
      }.awaitAll()

      val totalFound = groups.sumOf { it.size }
      val limited = HtmlTextUtils.interleaveResults(groups, query.limit.coerceAtLeast(1))
      PortalSearchResponseRecord(
        meta = PortalSearchMetaRecord(
          skillId = SkillId.Search.TALEO,
          query = query.query,
          location = query.location,
          targetsSearched = tenants.map { it.key },
          pagination = PaginationMetaRecord(
            page = query.page,
            count = limited.size,
            total = totalFound,
          ),
        ),
        results = limited,
      )
    }

  private suspend fun searchTenant(
    client: HttpClient,
    tenant: TaleoTenant,
    keyword: String,
    locFilter: String,
    isBareCustom: Boolean,
  ): List<ScrapedPostingRecord> {
    val sections = if (isBareCustom) {
      listOf(tenant.section, "1", "ex", "external").distinct()
    } else {
      listOf(tenant.section)
    }
    val session = initSession(client, tenant.subdomain, sections) ?: return emptyList()

    val apiUrl = "https://${encodePart(
      tenant.subdomain,
    )}.taleo.net/careersection/rest/jobboard/searchjobs?lang=en&portal=${encodePart(session.portal)}"
    val payloadJson = SkillToolJson.encodeToString(
      TaleoSearchPayload(
        fieldData = TaleoFieldData(fields = TaleoFieldValues(keyword = keyword, location = "")),
        filterSelectionParam = TaleoFilterParam(
          searchFilterSelections = listOf(TaleoFilterSelection(id = "POSTING_DATE", selectedValues = emptyList())),
        ),
      ),
    )

    val res = client.post(apiUrl) {
      contentType(ContentType.Application.Json)
      header(HttpHeaders.UserAgent, USER_AGENT)
      header(HttpHeaders.Accept, "application/json, text/javascript, */*; q=0.01")
      header("tz", "GMT-05:00")
      header("tzname", "America/New_York")
      header("X-Requested-With", "XMLHttpRequest")
      if (session.cookie.isNotEmpty()) {
        header(HttpHeaders.Cookie, session.cookie)
      }
      setBody(payloadJson)
    }
    if (!res.status.isSuccess()) {
      return emptyList()
    }

    val root = runCatching {
      SkillToolJson.parseToJsonElement(
        res.bodyAsText(),
      ).jsonObject
    }.getOrNull() ?: return emptyList()
    val reqs = root["requisitionList"]?.jsonArray ?: return emptyList()
    return reqs.mapNotNull { element ->
      parseRequisitionOrNull(element.jsonObject, tenant, session.section, locFilter)
    }
  }

  private suspend fun initSession(
    client: HttpClient,
    subdomain: String,
    sections: List<String>,
  ): TaleoSession? {
    for (sec in sections) {
      val url = "https://${encodePart(subdomain)}.taleo.net/careersection/${encodePart(sec)}/jobsearch.ftl?lang=en"
      val res = runCatching {
        client.get(url) { header(HttpHeaders.UserAgent, USER_AGENT) }
      }.getOrNull()
      if (res == null || !res.status.isSuccess()) {
        continue
      }

      val html = res.bodyAsText()
      val portal = portalParamRegex.find(html)?.groupValues?.getOrNull(1)
      if (!portal.isNullOrBlank()) {
        val cookies = res.headers.getAll(HttpHeaders.SetCookie)
          .orEmpty()
          .map { it.substringBefore(';').trim() }
          .filter { it.isNotEmpty() }
          .joinToString("; ")
        return TaleoSession(section = sec, portal = portal, cookie = cookies)
      }
    }
    return null
  }

  private fun parseRequisitionOrNull(
    req: JsonObject,
    tenant: TaleoTenant,
    section: String,
    locFilter: String,
  ): ScrapedPostingRecord? {
    val cols = req["column"]?.jsonArray?.map { it.jsonPrimitive.contentOrNull.orEmpty() } ?: emptyList()
    val linkedIdx = req["linkedColumn"]?.jsonPrimitive?.intOrNull ?: 0
    val rawTitle = cols.getOrNull(linkedIdx).orEmpty()
    val title = multiSpaceRegex.replace(HtmlTextUtils.stripHtmlTags(rawTitle), " ").trim()
    val jobId = req["contestNo"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
      .ifBlank { req["jobId"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty() }
    if (title.isBlank() || jobId.isBlank()) {
      return null
    }

    val otherCols = cols.filterIndexed { idx, _ -> idx != linkedIdx }
    val location = parseLocationsFromCols(otherCols, tenant.defaultLocation)
    if (locFilter.isNotEmpty() && locFilter !in location.lowercase()) {
      return null
    }

    val postedDate = parseDateFromCols(otherCols)
    val url = "https://${tenant.subdomain}.taleo.net/careersection/$section/jobdetail.ftl?job=${encodePart(
      jobId,
    )}&lang=en"

    return ScrapedPostingRecord(
      id = jobId,
      source = PostingSourceRecord(
        portal = SkillId.Search.TALEO.slug,
        channel = SkillId.Search.TALEO.channel.wireKey,
        board = "${tenant.subdomain}:$section",
      ),
      company = PostingCompanyRecord(name = tenant.name),
      role = PostingRoleRecord(title = title),
      location = PostingLocationRecord(raw = location),
      links = PostingLinksRecord(
        source = url,
        normalized = HtmlTextUtils.normalizeUrl(url),
        canonicalApply = url,
      ),
      dates = PostingDatesRecord(posted = postedDate.orEmpty()),
    )
  }

  private suspend fun detail(
    client: HttpClient,
    target: String,
    id: String?,
  ): PortalDetailResponseRecord {
    val resolved = resolveDetailTarget(target.trim(), id)
    val res = client.get(resolved.url) { header(HttpHeaders.UserAgent, USER_AGENT) }
    if (!res.status.isSuccess()) {
      error("Failed to fetch Taleo job detail: HTTP ${res.status.value}")
    }
    return parseDetailHtml(res.bodyAsText(), resolved)
  }

  private fun parseDetailHtml(html: String, resolved: TaleoDetailTarget): PortalDetailResponseRecord {
    val rawItems = parseJsStringArray(html, "api.fillList('requisitionDescriptionInterface', 'descRequisition'")
    val richBlocks = mutableListOf<String>()
    val metadataBlocks = mutableListOf<String>()
    rawItems.forEach { raw ->
      val stripped = if (raw.startsWith(RICH_PREFIX)) {
        raw.removePrefix(RICH_PREFIX)
      } else {
        raw
      }
      val text = HtmlTextUtils.stripHtmlTags(safeUrlDecode(stripped))
      if (text.isNotBlank()) {
        if (raw.startsWith(RICH_PREFIX) && text !in richBlocks) {
          richBlocks += text
        } else if (!raw.startsWith(RICH_PREFIX) && isMeaningfulMetaBlock(text, resolved.jobId)) {
          metadataBlocks += text
        }
      }
    }

    val ogTitle = ogTitleRegex.find(html)?.groupValues?.getOrNull(1)
    val fallbackTitle = ogTitle ?: metadataBlocks.firstOrNull() ?: "Job #${resolved.jobId}"
    val title = multiSpaceRegex.replace(HtmlTextUtils.decodeHtmlEntities(fallbackTitle), " ").trim()
    val location = metadataBlocks.firstOrNull { block ->
      (',' in block || '-' in block) && block != title && block != resolved.jobId && block.length < MAX_LOC_LENGTH
    } ?: "See Posting"
    val description = (richBlocks.ifEmpty { listOf(metadataBlocks.joinToString("\n")) })
      .joinToString("\n\n")
      .trim()

    return PortalDetailResponseRecord(
      posting = ScrapedPostingRecord(
        id = resolved.jobId,
        source = PostingSourceRecord(
          portal = SkillId.Search.TALEO.slug,
          channel = SkillId.Search.TALEO.channel.wireKey,
          board = resolved.boardKey,
        ),
        company = PostingCompanyRecord(name = resolved.companyName),
        role = PostingRoleRecord(title = title),
        location = PostingLocationRecord(raw = location),
        links = PostingLinksRecord(
          source = resolved.url,
          normalized = HtmlTextUtils.normalizeUrl(resolved.url),
          canonicalApply = resolved.url,
        ),
        description = description,
      ),
    )
  }

  private fun resolveDetailTarget(target: String, id: String?): TaleoDetailTarget {
    if (target.startsWith("http://", ignoreCase = true) || target.startsWith("https://", ignoreCase = true)) {
      val uri = URI.create(target)
      val subdomain = uri.host.orEmpty().substringBefore('.')
      val tenant = resolveTenant(subdomain)
      val jobFromUrl = urlJobParamRegex.find(target)?.groupValues?.getOrNull(1)?.let(::safeUrlDecode).orEmpty()
      val jobId = jobFromUrl.ifBlank { id?.trim().orEmpty() }
        .ifBlank { error("Missing Taleo job_id in URL or --id argument") }
      return TaleoDetailTarget(
        url = target,
        jobId = jobId,
        companyName = tenant.name,
        boardKey = "${tenant.subdomain}:${tenant.section}",
      )
    }
    val jobId = id?.trim()?.takeIf { it.isNotEmpty() }
      ?: error("Taleo detail requires either a full URL or target tenant + --id")
    val tenant = resolveTenant(target)
    val url = "https://${tenant.subdomain}.taleo.net/careersection/${tenant.section}/jobdetail.ftl?job=${encodePart(
      jobId,
    )}&lang=en"
    return TaleoDetailTarget(
      url = url,
      jobId = jobId,
      companyName = tenant.name,
      boardKey = "${tenant.subdomain}:${tenant.section}",
    )
  }

  private fun resolveTenant(raw: String): TaleoTenant {
    val trimmed = raw.trim()
    val lower = trimmed.lowercase()
    knownTenants[lower]?.let { return it }
    if (':' in trimmed) {
      val (subdomain, section) = trimmed.split(':', limit = 2)
      return TaleoTenant(
        key = subdomain.lowercase(),
        name = subdomain.replaceFirstChar { it.uppercase() },
        subdomain = subdomain,
        section = section.ifBlank { DEFAULT_SECTION },
        defaultLocation = "",
      )
    }
    return TaleoTenant(
      key = lower,
      name = trimmed.replaceFirstChar { it.uppercase() },
      subdomain = lower,
      section = DEFAULT_SECTION,
      defaultLocation = "",
    )
  }

  private fun parseLocationsFromCols(cols: List<String>, defaultLocation: String): String {
    for (col in cols) {
      val trimmed = col.trim()
      if (trimmed.startsWith("[\"")) {
        val parsed = runCatching { SkillToolJson.parseToJsonElement(trimmed) as? JsonArray }.getOrNull()
        if (parsed != null && parsed.isNotEmpty()) {
          return parsed.joinToString(", ") { elem ->
            HtmlTextUtils.decodeHtmlEntities(elem.jsonPrimitive.contentOrNull.orEmpty())
          }
        }
      }
    }
    return defaultLocation.ifBlank { "See Posting" }
  }

  private fun parseDateFromCols(cols: List<String>): String? = cols.firstNotNullOfOrNull { col ->
    val trimmed = HtmlTextUtils.decodeHtmlEntities(col).trim()
    trimmed.takeIf { dateRegex.matches(it) }
  }

  private fun isMeaningfulMetaBlock(text: String, jobId: String): Boolean = text != "true" &&
    text != "false" &&
    text != jobId &&
    text.any { !it.isDigit() } &&
    !text.startsWith("Submission for the position:")

  private fun parseJsStringArray(body: String, prefix: String): List<String> {
    val startIdx = body.indexOf(prefix)
    if (startIdx == -1) {
      return emptyList()
    }
    val arrStart = body.indexOf('[', startIdx)
    if (arrStart == -1) {
      return emptyList()
    }

    val items = mutableListOf<String>()
    var idx = arrStart + 1
    while (idx < body.length && body[idx] != ']') {
      val ch = body[idx]
      if (ch == '\'' || ch == '"') {
        val (value, nextIdx) = readQuotedString(body, idx, ch)
        items += value
        idx = nextIdx
      } else {
        idx++
      }
    }
    return items
  }

  private fun readQuotedString(
    body: String,
    startQuoteIdx: Int,
    quote: Char,
  ): Pair<String, Int> {
    val sb = StringBuilder()
    var idx = startQuoteIdx + 1
    while (idx < body.length) {
      val ch = body[idx]
      if (ch == '\\' && idx + 1 < body.length) {
        sb.append(body[idx + 1])
        idx += 2
      } else if (ch == quote) {
        return sb.toString() to (idx + 1)
      } else {
        sb.append(ch)
        idx++
      }
    }
    return sb.toString() to idx
  }

  private fun safeUrlDecode(raw: String): String =
    runCatching { URLDecoder.decode(raw, StandardCharsets.UTF_8) }.getOrDefault(raw)

  private fun encodePart(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8)

  /** Configuration metadata for a known Taleo employer career portal. */
  private data class TaleoTenant(
    /** Normalized lookup key for the Taleo tenant. */
    internal val key: String,
    /** Human-readable employer display name. */
    internal val name: String,
    /** Taleo career portal subdomain (`<subdomain>.taleo.net`). */
    internal val subdomain: String,
    /** Taleo career section path segment. */
    internal val section: String,
    /** Fallback location used when requisition columns omit location data. */
    internal val defaultLocation: String,
  )

  /** Bootstrapped Taleo HTTP session parameters required for search API requests. */
  private data class TaleoSession(
    /** Career section identifier used to initialize the session. */
    internal val section: String,
    /** Numeric Taleo portal identifier scraped from the search page. */
    internal val portal: String,
    /** Serialized `Cookie` header returned during session bootstrap. */
    internal val cookie: String,
  )

  /** Resolved Taleo job detail URL and board identifiers for fetching a requisition. */
  private data class TaleoDetailTarget(
    /** Fully qualified Taleo job detail page URL. */
    internal val url: String,
    /** Portal-native Taleo requisition/job identifier. */
    internal val jobId: String,
    /** Employer display name associated with the tenant. */
    internal val companyName: String,
    /** Composite `<subdomain>:<section>` board identifier. */
    internal val boardKey: String,
  )

  /** Request payload posted to the Taleo REST requisition search endpoint. */
  @Serializable
  private data class TaleoSearchPayload(
    /** Whether Taleo multiline requisition rendering is requested. */
    internal val multilineEnabled: Boolean = false,
    /** Sort criterion and order configuration for search results. */
    internal val sortingSelection: TaleoSortingSelection = TaleoSortingSelection(),
    /** Keyword and location field criteria for the search request. */
    internal val fieldData: TaleoFieldData,
    /** Primary search facet filter selections. */
    internal val filterSelectionParam: TaleoFilterParam,
    /** Advanced search facet filter selections. */
    internal val advancedSearchFiltersSelectionParam: TaleoFilterParam = TaleoFilterParam(),
    /** 1-based result page index. */
    internal val pageNo: Int = 1,
  )

  /** Sort order configuration included in a Taleo search payload. */
  @Serializable
  private data class TaleoSortingSelection(
    /** Taleo sort column selector code (`"3"` = posting date). */
    internal val sortBySelectionParam: String = "3",
    /** Stringified boolean controlling ascending (`"true"`) vs descending (`"false"`) order. */
    internal val ascendingSortingOrder: String = "false",
  )

  /** Field criteria container embedded in a Taleo search payload. */
  @Serializable
  private data class TaleoFieldData(
    /** Nested keyword and location filter values. */
    internal val fields: TaleoFieldValues,
    /** Validation flag expected by the Taleo REST search endpoint. */
    internal val valid: Boolean = true,
  )

  /** Keyword and location query fields serialized for Taleo requisition search. */
  @Serializable
  private data class TaleoFieldValues(
    /** Free-text search keyword sent under the `KEYWORD` JSON field. */
    @SerialName("KEYWORD")
    internal val keyword: String,
    /** Location filter string sent under the `LOCATION` JSON field. */
    @SerialName("LOCATION")
    internal val location: String,
  )

  /** Wrapper for facet filter selections sent to the Taleo search endpoint. */
  @Serializable
  private data class TaleoFilterParam(
    /** Active facet filter selections forwarded to the Taleo search endpoint. */
    internal val searchFilterSelections: List<TaleoFilterSelection> = emptyList(),
  )

  /** Single Taleo search facet filter with its selected option codes. */
  @Serializable
  private data class TaleoFilterSelection(
    /** Taleo facet identifier (e.g., `"POSTING_DATE"`). */
    internal val id: String,
    /** Selected facet option codes. */
    internal val selectedValues: List<String> = emptyList(),
  )
}
