package dev.fnc314.aijobtracker.frontend.cli.scrape

import dev.fnc314.aijobtracker.backend.enrichment.HunterClient
import dev.fnc314.aijobtracker.backend.enrichment.HunterCompanyInfo
import dev.fnc314.aijobtracker.records.parser.PostingCompanyRecord
import dev.fnc314.aijobtracker.records.parser.PostingLinksRecord
import dev.fnc314.aijobtracker.records.parser.PostingRoleRecord
import dev.fnc314.aijobtracker.records.parser.PostingSourceRecord
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HunterCompanyMetadataEnricherTest {
  @Test
  fun `given repeated company domains when enriching then make one lookup and attach metadata`() {
    val lookups = mutableListOf<String>()
    val client = HunterClient { domain ->
      lookups.add(domain)
      hunterInfo()
    }
    val enricher = HunterCompanyMetadataEnricher(client)

    val result = enricher.enrich(
      listOf(
        eligible(posting("one", "Acme", "acme.example")),
        eligible(posting("two", "Acme", "www.acme.example")),
      ),
    )

    assertEquals(listOf("acme.example"), lookups)
    assertEquals(2, result.postings.size)
    assertNotNull(result.postings.first().hunterCompanyMetadata)
    assertEquals(emptyList(), result.warnings)
  }

  @Test
  fun `given no Hunter client or shared ATS domain when enriching then preserve roles without invented metadata`() {
    val missingKeyResult = HunterCompanyMetadataEnricher(null).enrich(
      listOf(eligible(posting("no-key", "Acme", "acme.example"))),
    )
    val lookups = mutableListOf<String>()
    val atsResult = HunterCompanyMetadataEnricher(
      HunterClient { domain ->
        lookups.add(domain)
        hunterInfo()
      },
    ).enrich(
      listOf(eligible(posting("ats", "Acme", "", "https://boards.greenhouse.io/acme/jobs/1"))),
    )

    assertNull(missingKeyResult.postings.single().hunterCompanyMetadata)
    assertTrue(missingKeyResult.warnings.single().contains("HUNTER_IO_API_KEY"))
    assertTrue(lookups.isEmpty())
    assertNull(atsResult.postings.single().hunterCompanyMetadata)
    assertEquals(emptyList(), atsResult.warnings)
  }

  @Test
  fun `given Hunter returns no data or throws when enriching then retain the posting and report warnings`() {
    val noData = HunterCompanyMetadataEnricher(HunterClient { emptyHunterInfo() }).enrich(
      listOf(eligible(posting("empty", "Acme", "acme.example"))),
    )
    val failed = HunterCompanyMetadataEnricher(HunterClient { throw IllegalStateException("rate limited") }).enrich(
      listOf(eligible(posting("failure", "Acme", "acme.example"))),
    )

    assertEquals("failure", failed.postings.single().posting.id)
    assertNull(noData.postings.single().hunterCompanyMetadata)
    assertTrue(noData.warnings.single().contains("no company metadata"))
    assertEquals(1, failed.postings.size)
    assertTrue(failed.warnings.single().contains("rate limited"))
  }

  private fun eligible(posting: ScrapedPostingRecord) = ScrapeEligiblePosting(
    posting = posting,
    availability = ScrapeAvailability.UNVERIFIED,
    availabilityEvidence = "No availability signal was returned.",
  )

  private fun posting(
    id: String,
    company: String,
    domain: String,
    url: String = "https://$domain/jobs/$id",
  ) = ScrapedPostingRecord(
    id = id,
    source = PostingSourceRecord(portal = "greenhouse-search"),
    company = PostingCompanyRecord(name = company, domain = domain),
    role = PostingRoleRecord(title = "Senior Kotlin Engineer"),
    links = PostingLinksRecord(source = url),
  )

  private fun hunterInfo() = HunterCompanyInfo(
    id = "hunter-acme",
    name = "Acme Incorporated",
    industry = "Software",
    subIndustry = "Developer Tools",
    sector = "Technology",
    linkedinHandle = "company/acme",
    twitterHandle = null,
    crunchbaseHandle = null,
    logoUrl = null,
    description = "Software company.",
    foundedYear = 2000,
    companyType = "PRIVATE",
    employees = "51-200",
    employeesCount = 100,
    location = "Pittsburgh, PA",
    city = "Pittsburgh",
    state = "Pennsylvania",
    country = "United States",
    tags = listOf("software"),
    raised = null,
  )

  private fun emptyHunterInfo() = HunterCompanyInfo(
    id = null,
    name = null,
    industry = null,
    subIndustry = null,
    sector = null,
    linkedinHandle = null,
    twitterHandle = null,
    crunchbaseHandle = null,
    logoUrl = null,
    description = null,
    foundedYear = null,
    companyType = null,
    employees = null,
    employeesCount = null,
    location = null,
    city = null,
    state = null,
    country = null,
    tags = null,
    raised = null,
  )
}
