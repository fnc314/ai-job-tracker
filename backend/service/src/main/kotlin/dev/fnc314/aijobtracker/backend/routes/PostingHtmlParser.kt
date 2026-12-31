package dev.fnc314.aijobtracker.backend.routes

import dev.fnc314.aijobtracker.backend.ranking.RankScorer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

private const val HTTP_CONNECT_TIMEOUT_SECONDS: Long = 10L
private const val HTTP_READ_TIMEOUT_SECONDS: Long = 15L
private const val HTTP_SUCCESS_MIN: Int = 200
private const val HTTP_SUCCESS_MAX: Int = 299
private const val MIN_SLUG_SEGMENT_LENGTH: Int = 4

/**
 * Fetches and parses job posting HTML or raw text into structured metadata and clean copy.
 */
internal object PostingHtmlParser {
  private val httpClient: HttpClient = HttpClient.newBuilder()
    .followRedirects(HttpClient.Redirect.NORMAL)
    .connectTimeout(Duration.ofSeconds(HTTP_CONNECT_TIMEOUT_SECONDS))
    .build()
  private val lenientJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }
  private val authWallTitles = setOf(
    "sign in",
    "log in",
    "login",
    "linkedin",
    "join linkedin",
    "just a moment",
    "access denied",
  )
  private val thirdPartyJobBoardHosts = setOf(
    "linkedin.com", "ashbyhq.com", "greenhouse.io", "lever.co", "myworkdayjobs.com",
    "workday.com", "smartrecruiters.com", "icims.com", "jobvite.com", "indeed.com",
  )

  /** Rewrites supported job board URLs (such as LinkedIn job views) to guest-accessible fetch URLs. */
  internal fun resolveFetchUrl(rawUrl: String): String {
    val linkedInId = Regex(
      "(?:linkedin\\.com/jobs/view/(?:[^/?#]*-)?|urn:li:jobPosting:|currentJobId=)(\\d{6,})",
      RegexOption.IGNORE_CASE,
    ).find(rawUrl)?.groupValues?.getOrNull(1)
    return if (linkedInId != null) {
      "https://www.linkedin.com/jobs-guest/jobs/api/jobPosting/$linkedInId"
    } else {
      rawUrl.trim()
    }
  }

  /** Fetches [url] or parses [rawText] directly into structured [ParsedPostingData]. */
  internal fun fetchAndParsePosting(url: String?, rawText: String?): ParsedPostingData {
    if (!rawText.isNullOrBlank()) {
      val extracted = RankScorer.extractJobInfo(rawText)
      return ParsedPostingData(
        company = extracted.company.takeIf { it.isNotBlank() },
        role = extracted.role.takeIf { it.isNotBlank() },
        location = extracted.location.takeIf { it.isNotBlank() },
        companyWebsite = url?.let(::extractDirectCompanyWebsite),
        postingText = rawText.trim(),
      )
    }
    if (url.isNullOrBlank()) {
      return ParsedPostingData()
    }
    val primaryUrl = resolveFetchUrl(url)
    val html = fetchHtmlText(primaryUrl)
      ?: if (primaryUrl != url.trim()) {
        fetchHtmlText(url.trim())
      } else {
        null
      }
    return parsePostingHtml(html.orEmpty(), url)
  }

  /** Extracts company, role, location, links, and normalized body copy from posting [html] and [originalUrl]. */
  internal fun parsePostingHtml(html: String, originalUrl: String): ParsedPostingData {
    val jsonLd = extractJsonLd(html)
    val card = extractCardMetadata(html)
    val urlHints = parseUrlHints(originalUrl)
    val ogSiteName = PostingHtmlText.extractMetaContent(html, "property", "og:site_name")
      ?.let { cleanSiteCompanyName(PostingHtmlText.decodeHtmlEntities(it)) }
    val knownCompanyHint = card.company?.takeIf { !isAuthWall(it) }
      ?: jsonLd.company?.takeIf { !isAuthWall(it) }
      ?: ogSiteName?.takeIf { !isAuthWall(it) }
      ?: urlHints.company

    val rawTitle = PostingHtmlText.extractMetaContent(html, "property", "og:title")
      ?: PostingHtmlText.extractTitleTag(html)
      ?: ""
    val (titleCompany, titleRole) = parsePostingTitle(
      rawTitle = PostingHtmlText.decodeHtmlEntities(rawTitle).trim(),
      hasKnownCompany = knownCompanyHint != null,
    )

    val resolvedRole = listOf(card.role, jsonLd.role, card.firstH1Role, titleRole)
      .firstOrNull { !it.isNullOrBlank() && !isAuthWall(it) }
      ?: urlHints.role
    val resolvedCompany = knownCompanyHint ?: titleCompany?.takeIf { !isAuthWall(it) }
    val resolvedLocation = card.location ?: jsonLd.location
    val companyWebsite = jsonLd.website
      ?: card.applyHref?.let(::extractDirectCompanyWebsite)
      ?: urlHints.website
      ?: extractDirectCompanyWebsite(originalUrl)

    val structuredPosting = buildStructuredPostingText(
      html = html,
      jsonLd = jsonLd,
      resolvedRole = resolvedRole,
      resolvedCompany = resolvedCompany,
      resolvedLocation = resolvedLocation,
    )

    return ParsedPostingData(
      company = resolvedCompany,
      role = resolvedRole,
      location = resolvedLocation,
      companyLinkedinUrl = card.companyLinkedinUrl ?: jsonLd.linkedinUrl,
      companyWebsite = companyWebsite,
      postingText = structuredPosting,
    )
  }

  private fun extractCardMetadata(html: String): CardMetadata {
    val roleFromCard = Regex(
      "class=[\"'](?:top-card-layout__title|topcard__title)[^\"']*[\"'][^>]*>([\\s\\S]*?)</h[12]>",
      RegexOption.IGNORE_CASE,
    ).find(html)?.groupValues?.getOrNull(1)?.let(PostingHtmlText::cleanInlineHtml)
    val firstH1Role = Regex("<h1[^>]*>([\\s\\S]*?)</h1>", RegexOption.IGNORE_CASE)
      .find(html)?.groupValues?.getOrNull(1)?.let(PostingHtmlText::cleanInlineHtml)

    val orgLinkMatch = Regex(
      "class=[\"']topcard__org-name-link[^\"']*[\"'][^>]*href=[\"']([^\"']+)[\"'][^>]*>([\\s\\S]*?)</a>",
      RegexOption.IGNORE_CASE,
    ).find(html)
    val companyFromCard = (
      orgLinkMatch?.groupValues?.getOrNull(2)
        ?: Regex("class=[\"']topcard__flavor[^\"']*[\"'][^>]*>([\\s\\S]*?)</span>", RegexOption.IGNORE_CASE)
          .find(html)?.groupValues?.getOrNull(1)
      )?.let(PostingHtmlText::cleanInlineHtml)
    val companyLinkedinUrl = orgLinkMatch?.groupValues?.getOrNull(1)
      ?.let { PostingHtmlText.decodeHtmlEntities(it).substringBefore("?") }
      ?.takeIf { it.isNotBlank() }

    val locationFromCard = Regex(
      "class=[\"']topcard__flavor topcard__flavor--bullet[^\"']*[\"'][^>]*>([\\s\\S]*?)</span>",
      RegexOption.IGNORE_CASE,
    ).find(html)?.groupValues?.getOrNull(1)?.let(PostingHtmlText::cleanInlineHtml)

    val applyHref = Regex(
      "class=[\"']topcard__link[^\"']*[\"'][^>]*href=[\"']([^\"']+)[\"']",
      RegexOption.IGNORE_CASE,
    ).find(html)?.groupValues?.getOrNull(1)?.let(PostingHtmlText::decodeHtmlEntities)

    return CardMetadata(
      role = roleFromCard,
      firstH1Role = firstH1Role,
      company = companyFromCard,
      companyLinkedinUrl = companyLinkedinUrl,
      location = locationFromCard,
      applyHref = applyHref,
    )
  }

  private fun buildStructuredPostingText(
    html: String,
    jsonLd: JsonLdFields,
    resolvedRole: String?,
    resolvedCompany: String?,
    resolvedLocation: String?,
  ): String {
    val descriptionDiv = PostingHtmlText.extractDivContent(html, "show-more-less-html__markup")
      ?: PostingHtmlText.extractDivContent(html, "description__text")
    val metaDescription = PostingHtmlText.extractMetaContent(html, "property", "og:description")
      ?: PostingHtmlText.extractMetaContent(html, "name", "description")
      ?: ""
    val bodyText = descriptionDiv?.let(PostingHtmlText::cleanBlockHtml)
      ?: jsonLd.description?.let(PostingHtmlText::cleanBlockHtml)
      ?: PostingHtmlText.stripHtml(html)
    val combinedBody = PostingHtmlText.decodeHtmlEntities(
      listOf(metaDescription, bodyText).filter { it.isNotBlank() }.joinToString("\n\n"),
    ).trim()

    return buildString {
      if (!resolvedRole.isNullOrBlank() && !resolvedCompany.isNullOrBlank()) {
        appendLine("$resolvedRole at $resolvedCompany")
      } else if (!resolvedRole.isNullOrBlank()) {
        appendLine(resolvedRole)
      }
      if (!resolvedLocation.isNullOrBlank()) {
        appendLine("Location: $resolvedLocation")
      }
      if (combinedBody.isNotBlank()) {
        if (isNotEmpty()) {
          appendLine()
        }
        append(combinedBody)
      }
    }.trim()
  }

  private fun fetchHtmlText(targetUrl: String): String? = runCatching {
    val request = HttpRequest.newBuilder(URI.create(targetUrl))
      .timeout(Duration.ofSeconds(HTTP_READ_TIMEOUT_SECONDS))
      .header(
        "User-Agent",
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
      )
      .header("Accept-Language", "en-US,en;q=0.9")
      .GET()
      .build()
    val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())
    if (response.statusCode() in HTTP_SUCCESS_MIN..HTTP_SUCCESS_MAX) {
      response.body()
    } else {
      null
    }
  }.getOrNull()

  private fun extractJsonLd(html: String): JsonLdFields {
    val blocks = Regex(
      "<script[^>]+type=[\"']application/ld\\+json[\"'][^>]*>([\\s\\S]*?)</script>",
      RegexOption.IGNORE_CASE,
    )
      .findAll(html)
    return blocks
      .mapNotNull { match -> parseJsonLdMatch(match.groupValues.getOrNull(1)?.trim().orEmpty()) }
      .firstOrNull()
      ?: JsonLdFields()
  }

  private fun parseJsonLdMatch(raw: String): JsonLdFields? {
    if (raw.isBlank()) {
      return null
    }
    val elem = runCatching { lenientJson.parseToJsonElement(raw) }.getOrNull() ?: return null
    val candidates = when (elem) {
      is JsonObject -> listOf(elem)
      is JsonArray -> elem.mapNotNull { it as? JsonObject }
      else -> emptyList()
    }
    val jobObj = candidates.firstOrNull { obj ->
      val type = obj["@type"]?.jsonPrimitive?.contentOrNull.orEmpty()
      type.equals("JobPosting", ignoreCase = true) || obj.containsKey("hiringOrganization")
    } ?: return null

    val orgObj = jobObj["hiringOrganization"] as? JsonObject
    val sameAs = orgObj?.get("sameAs")?.jsonPrimitive?.contentOrNull
    val locObj = jobObj["jobLocation"] as? JsonObject
    val addrObj = locObj?.get("address") as? JsonObject
    val city = addrObj?.get("addressLocality")?.jsonPrimitive?.contentOrNull
    val region = addrObj?.get("addressRegion")?.jsonPrimitive?.contentOrNull
    val loc = listOfNotNull(city, region).filter { it.isNotBlank() }.joinToString(", ").takeIf { it.isNotBlank() }

    return JsonLdFields(
      company = orgObj?.get("name")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
      role = jobObj["title"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
      location = loc,
      website = sameAs?.takeIf { "linkedin.com" !in it.lowercase() }?.let(::extractDirectCompanyWebsite),
      linkedinUrl = sameAs?.takeIf { "linkedin.com" in it.lowercase() },
      description = jobObj["description"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
    )
  }

  private fun extractDirectCompanyWebsite(rawUrl: String): String? {
    val host = runCatching { URI.create(rawUrl.trim()).host }.getOrNull()?.lowercase() ?: return null
    val stripped = host.removePrefix("www.")
    val isThirdParty = thirdPartyJobBoardHosts.any { board -> stripped == board || stripped.endsWith(".$board") }
    if (isThirdParty || "." !in stripped) {
      return null
    }
    val rootDomain = stripped
      .removePrefix("careers.")
      .removePrefix("jobs.")
      .removePrefix("apply.")
      .removePrefix("join.")
    val brand = rootDomain.substringBefore(".")
    return if (rootDomain.endsWith(".jobs") || rootDomain.endsWith(".careers")) {
      "https://$brand.com"
    } else {
      "https://$rootDomain"
    }
  }

  private fun parseUrlHints(rawUrl: String): UrlHints {
    val uri = runCatching { URI.create(rawUrl.trim()) }.getOrNull() ?: return UrlHints()
    val host = uri.host?.lowercase()?.removePrefix("www.") ?: ""
    val path = uri.path.orEmpty()

    if ("linkedin.com" in host) {
      val (linkedInCompany, linkedInRole) = parseLinkedInSlugHint(rawUrl)
      return UrlHints(company = linkedInCompany, role = linkedInRole)
    }

    val atsCompanyMatch = Regex(
      "(?:jobs\\.ashbyhq\\.com|(?:boards|job-boards)\\.greenhouse\\.io|jobs\\.lever\\.co)/([^/?#]+)",
    )
      .find(rawUrl)?.groupValues?.getOrNull(1)
    if (!atsCompanyMatch.isNullOrBlank()) {
      return UrlHints(company = humanizeSlug(atsCompanyMatch))
    }

    val workdayMatch = Regex("([^./]+)\\.wd\\d+\\.myworkdayjobs\\.com", RegexOption.IGNORE_CASE).find(host)
    if (workdayMatch != null) {
      val rawRoleSeg = path.trimEnd('/').substringAfterLast('/').replace(Regex("_JR[0-9A-Za-z-]+$"), "")
      val roleHint = rawRoleSeg.takeIf { "-" in it && it.length > MIN_SLUG_SEGMENT_LENGTH }?.let(::humanizeSlug)
      return UrlHints(company = humanizeSlug(workdayMatch.groupValues[1]), role = roleHint)
    }

    val domainWebsite = extractDirectCompanyWebsite(rawUrl)
    val cleanBrandHost = host
      .removePrefix("careers.")
      .removePrefix("jobs.")
      .removePrefix("apply.")
      .removePrefix("join.")
    val domainCompany = cleanBrandHost.substringBefore(".").takeIf { it.length > 1 }?.let(::humanizeSlug)
    val slugSegment = path.split('/').lastOrNull { seg ->
      seg.contains('-') && !seg.matches(Regex("^\\d+$")) && seg.length > MIN_SLUG_SEGMENT_LENGTH
    }
    return UrlHints(company = domainCompany, role = slugSegment?.let(::humanizeSlug), website = domainWebsite)
  }

  private fun parseLinkedInSlugHint(url: String): Pair<String?, String?> {
    val slugMatch = Regex("linkedin\\.com/jobs/view/([a-z0-9-]+?)-\\d{6,}", RegexOption.IGNORE_CASE).find(url)
      ?: return null to null
    val slug = slugMatch.groupValues[1]
    val atParts = slug.split("-at-", limit = 2)
    return if (atParts.size == 2) {
      humanizeSlug(atParts[1]) to humanizeSlug(atParts[0])
    } else {
      null to humanizeSlug(slug)
    }
  }

  private fun humanizeSlug(slug: String): String =
    slug.split('-').filter { it.isNotBlank() }.joinToString(" ") { word ->
      word.replaceFirstChar {
        if (it.isLowerCase()) {
          it.titlecase()
        } else {
          it.toString()
        }
      }
    }

  private fun cleanSiteCompanyName(raw: String): String? {
    val cleaned = raw
      .replace(Regex("\\.(jobs|careers|com)$", RegexOption.IGNORE_CASE), "")
      .replace(Regex("\\s+(Careers|Jobs)$", RegexOption.IGNORE_CASE), "")
      .trim()
    val lower = cleaned.lowercase()
    val boardNames = setOf("linkedin", "indeed", "glassdoor", "greenhouse", "lever", "ashby", "workday")
    if (cleaned.isBlank() || lower in boardNames) {
      return null
    }
    return if (cleaned == lower) {
      humanizeSlug(cleaned.replace(' ', '-'))
    } else {
      cleaned
    }
  }

  private fun parsePostingTitle(rawTitle: String, hasKnownCompany: Boolean = false): Pair<String?, String?> {
    val stripped = rawTitle
      .replace(Regex("\\s*\\|\\s*LinkedIn.*$", RegexOption.IGNORE_CASE), "")
      .replace(Regex("\\s*-\\s*Job\\s*ID:\\s*[A-Za-z0-9-]+", RegexOption.IGNORE_CASE), "")
      .trim()
    if (stripped.isBlank() || isAuthWall(stripped)) {
      return null to null
    }

    val pipeParts = stripped.split(Regex("\\s*\\|\\s*"), limit = 2)
    if (pipeParts.size == 2) {
      return cleanSiteCompanyName(pipeParts[1]) to pipeParts[0].trim().takeIf { it.isNotBlank() }
    }

    val hiringSplit = stripped.split(Regex("\\s+hiring\\s+", RegexOption.IGNORE_CASE), limit = 2)
    if (hiringSplit.size == 2) {
      val comp = hiringSplit[0].trim().takeIf { it.isNotBlank() && !isAuthWall(it) }
      val role = hiringSplit[1].replace(Regex("\\s+in\\s+.*$", RegexOption.IGNORE_CASE), "").trim()
      return comp to role.takeIf { it.isNotBlank() }
    }

    val atSplit = stripped.split(Regex("\\s+at\\s+", RegexOption.IGNORE_CASE), limit = 2)
    if (atSplit.size == 2) {
      return cleanSiteCompanyName(atSplit[1]) to atSplit[0].trim().takeIf { it.isNotBlank() }
    }

    if (!hasKnownCompany) {
      val dashSplit = stripped.split(Regex("\\s+-\\s+|\\s+–\\s+"), limit = 2)
      if (dashSplit.size == 2) {
        return dashSplit[1].trim().takeIf { it.isNotBlank() } to dashSplit[0].trim().takeIf { it.isNotBlank() }
      }
    }
    return null to stripped
  }

  private fun isAuthWall(text: String): Boolean = text.trim().lowercase() in authWallTitles

  /** Metadata scraped from top-card HTML elements on a job posting page. */
  private data class CardMetadata(
    /** Role title extracted from the top-card header element. */
    internal val role: String? = null,
    /** Fallback role title extracted from the first `<h1>` heading. */
    internal val firstH1Role: String? = null,
    /** Company name extracted from the top-card organization link or flavor span. */
    internal val company: String? = null,
    /** Company LinkedIn profile URL extracted from the top-card link. */
    internal val companyLinkedinUrl: String? = null,
    /** Location string extracted from the top-card bullet span. */
    internal val location: String? = null,
    /** External apply link href extracted from the top-card link element. */
    internal val applyHref: String? = null,
  )

  /** Structured posting fields extracted from embedded JSON-LD `JobPosting` blocks. */
  private data class JsonLdFields(
    /** Hiring organization name from JSON-LD `JobPosting`. */
    internal val company: String? = null,
    /** Job title from JSON-LD `JobPosting`. */
    internal val role: String? = null,
    /** Formatted locality/region string from JSON-LD `jobLocation`. */
    internal val location: String? = null,
    /** Direct company website derived from JSON-LD `sameAs`. */
    internal val website: String? = null,
    /** Company LinkedIn URL derived from JSON-LD `sameAs`. */
    internal val linkedinUrl: String? = null,
    /** Raw HTML or text description from JSON-LD `description`. */
    internal val description: String? = null,
  )

  /** Company, role, and website hints inferred from a posting URL structure. */
  private data class UrlHints(
    /** Company name inferred from the posting URL host or ATS path slug. */
    internal val company: String? = null,
    /** Role title inferred from the posting URL path slug. */
    internal val role: String? = null,
    /** Direct company website inferred from a non-job-board URL host. */
    internal val website: String? = null,
  )
}
