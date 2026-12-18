package dev.fnc314.aijobtracker.backend.enrichment

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FirecrawlDataSourcesConfigLoaderTest {
  @Test
  fun `loads configured provider routing from shared records`() {
    val config = FirecrawlDataSourcesConfigLoader.load(
      File("../..", ".config/firecrawl/providers.json"),
    )

    assertEquals("iX547VpDzh9", config.teamId)
    assertEquals("2.0.0", config.version)
    assertEquals(1200, config.creditBudget.monthlyLimit)
    assertEquals(18, config.providers.size)
    assertTrue(config.providers.values.all { it.enabled })
    assertEquals(listOf("companyenrich"), config.pipelines.companyMetadataEnrichment.primary)
  }
}
