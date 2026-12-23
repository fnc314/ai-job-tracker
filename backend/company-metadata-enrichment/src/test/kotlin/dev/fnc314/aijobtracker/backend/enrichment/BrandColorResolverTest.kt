package dev.fnc314.aijobtracker.backend.enrichment

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Unit tests for [BrandColorResolver].
 */
internal class BrandColorResolverTest {

  @Test
  fun persistedColorTakesPrecedenceWhenValid() {
    val resolved = BrandColorResolver.resolve(
      companyName = "Google",
      persistedColor = " #ab12cd ",
    )
    assertEquals("#AB12CD", resolved)
  }

  @Test
  fun knownBrandPaletteResolvesBySlug() {
    assertEquals("#4285F4", BrandColorResolver.resolve("Google"))
    assertEquals("#635BFF", BrandColorResolver.resolve("Stripe, Inc."))
    assertEquals("#004977", BrandColorResolver.resolve("Capital One"))
  }

  @Test
  fun unknownCompanyFallsBackToDefault() {
    assertEquals(
      BrandColorResolver.DEFAULT_PROMINENT_COLOR,
      BrandColorResolver.resolve("Acme Totally Unknown Corp"),
    )
  }

  @Test
  fun invalidHexNormalizesToNull() {
    assertNull(BrandColorResolver.normalizeHex("not-a-color"))
    assertNull(BrandColorResolver.normalizeHex("#12345"))
    assertEquals("#1E3A8A", BrandColorResolver.normalizeHex("1e3a8a"))
  }
}
