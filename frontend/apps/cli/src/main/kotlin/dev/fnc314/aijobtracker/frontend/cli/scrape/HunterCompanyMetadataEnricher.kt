package dev.fnc314.aijobtracker.frontend.cli.scrape

import dev.fnc314.aijobtracker.backend.enrichment.HunterClient
import dev.fnc314.aijobtracker.backend.enrichment.HunterCompanyInfo
import dev.fnc314.aijobtracker.backend.enrichment.HunterHttpClient
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/**
 * Output of enriching eligible scrape postings with Hunter company metadata.
 */
internal data class HunterEnrichmentResult(
  /** Enriched postings formatted for the current-run scrape report. */
  internal val postings: List<ScrapeRunReportPosting>,
  /** Non-fatal warnings recorded during Hunter enrichment. */
  internal val warnings: List<String>,
)

/**
 * Enriches eligible scraped postings with company profile metadata from Hunter.io.
 */
internal class HunterCompanyMetadataEnricher(private val hunterClient: HunterClient?) {
  /** Enriches [postings] with deduplicated company domain lookups up to [MAX_LOOKUPS]. */
  internal fun enrich(postings: List<ScrapeEligiblePosting>): HunterEnrichmentResult {
    val client = hunterClient
    if (client == null) {
      return HunterEnrichmentResult(
        postings = postings.map(::toReportPosting),
        warnings = listOf("Hunter company metadata enrichment skipped because HUNTER_IO_API_KEY is not configured."),
      )
    }
    return enrichWithClient(postings, client)
  }

  private fun enrichWithClient(postings: List<ScrapeEligiblePosting>, client: HunterClient): HunterEnrichmentResult {
    val metadataByDomain = linkedMapOf<String, HunterCompanyInfo?>()
    val warnings = linkedSetOf<String>()
    val reportPostings = postings.map { eligible ->
      val domain = companyDomain(eligible.posting)
      val metadata = lookupMetadata(domain, client, metadataByDomain, warnings)
      toReportPosting(eligible, domain, metadata)
    }
    return HunterEnrichmentResult(reportPostings, warnings.toList())
  }

  private fun lookupMetadata(
    domain: String?,
    client: HunterClient,
    metadataByDomain: MutableMap<String, HunterCompanyInfo?>,
    warnings: MutableSet<String>,
  ): HunterCompanyInfo? {
    if (domain == null) {
      return null
    }
    if (metadataByDomain.containsKey(domain)) {
      return metadataByDomain[domain]
    }
    if (metadataByDomain.size >= MAX_LOOKUPS) {
      warnings.add(
        "Hunter enrichment stopped after $MAX_LOOKUPS unique company domains; remaining postings were left unchanged.",
      )
      return null
    }
    val result = try {
      client(domain)
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (exception: IOException) {
      return recordFailure(domain, exception, metadataByDomain, warnings)
    } catch (exception: IllegalStateException) {
      return recordFailure(domain, exception, metadataByDomain, warnings)
    } catch (exception: IllegalArgumentException) {
      return recordFailure(domain, exception, metadataByDomain, warnings)
    }
    val metadata = result?.takeIf { it.hasUsefulMetadata() }
    if (metadata == null) {
      warnings.add("Hunter returned no company metadata for $domain; the posting was retained unchanged.")
    }
    metadataByDomain[domain] = metadata
    return metadata
  }

  private fun recordFailure(
    domain: String,
    exception: Exception,
    metadataByDomain: MutableMap<String, HunterCompanyInfo?>,
    warnings: MutableSet<String>,
  ): HunterCompanyInfo? {
    warnings.add("Hunter lookup failed for $domain: ${exception.message ?: exception.javaClass.simpleName}")
    metadataByDomain[domain] = null
    return null
  }

  private fun toReportPosting(
    eligible: ScrapeEligiblePosting,
    domain: String? = null,
    metadata: HunterCompanyInfo? = null,
  ): ScrapeRunReportPosting = ScrapeRunReportPosting(
    posting = eligible.posting,
    availability = eligible.availability,
    availabilityEvidence = eligible.availabilityEvidence,
    hunterCompanyMetadata = metadata?.let { info ->
      domain?.let { ScrapeHunterCompanyMetadata(domain = it, company = info) }
    },
  )

  private fun companyDomain(posting: ScrapedPostingRecord): String? {
    val suppliedDomain = posting.company.domain.ifBlank { posting.company.website }
    val suppliedHost = normalizeHost(suppliedDomain)
    if (suppliedHost != null) {
      return suppliedHost.takeUnless(::isSharedPortalHost)
    }

    val postingUrl = posting.links.canonicalApply.ifBlank { posting.links.source }
    return normalizeHost(postingUrl)?.takeUnless(::isSharedPortalHost)
  }

  private fun normalizeHost(value: String): String? {
    val raw = value.trim()
    if (raw.isBlank()) {
      return null
    }
    val uri = try {
      URI(
        if (raw.contains("://")) {
          raw
        } else {
          "https://$raw"
        },
      )
    } catch (_: URISyntaxException) {
      null
    }
    val host = uri?.host ?: raw.substringBefore('/').substringBefore('?').substringBefore('#')
    return host.trim().trimEnd('.').removePrefix("www.").lowercase(Locale.ROOT).takeIf(String::isNotBlank)
  }

  private fun isSharedPortalHost(host: String): Boolean = SHARED_PORTAL_HOSTS.any { portalHost ->
    host == portalHost || host.endsWith(".$portalHost")
  }

  private fun HunterCompanyInfo.hasUsefulMetadata(): Boolean {
    val textValues = listOfNotNull(
      name,
      industry,
      subIndustry,
      sector,
      linkedinHandle,
      twitterHandle,
      crunchbaseHandle,
      logoUrl,
      description,
      companyType,
      employees,
      location,
      city,
      state,
      country,
    )
    return textValues.any(String::isNotBlank) ||
      foundedYear != null ||
      employeesCount != null ||
      tags.orEmpty().isNotEmpty() ||
      raised != null
  }

  /** Configuration constants and factory helpers for [HunterCompanyMetadataEnricher]. */
  internal companion object {
    /** Maximum unique company domains queried per scrape run. */
    internal const val MAX_LOOKUPS = 20

    /** Environment variable holding the Hunter.io API key. */
    internal const val API_KEY_ENV = "HUNTER_IO_API_KEY"

    /** Shared ATS and job-board hostnames excluded from company domain inference. */
    internal val SHARED_PORTAL_HOSTS = setOf(
      "ashbyhq.com",
      "freehire.com",
      "greenhouse.io",
      "hnhiring.com",
      "icims.com",
      "lever.co",
      "linkedin.com",
      "myworkdayjobs.com",
      "remoteok.com",
      "smartrecruiters.com",
      "taleo.net",
      "workday.com",
    )

    /** Creates an enricher backed by `HUNTER_IO_API_KEY` when set in the environment. */
    internal fun configured(): HunterCompanyMetadataEnricher {
      val apiKey = System.getenv(API_KEY_ENV)?.takeIf(String::isNotBlank)
      return HunterCompanyMetadataEnricher(apiKey?.let(::HunterHttpClient))
    }
  }
}
