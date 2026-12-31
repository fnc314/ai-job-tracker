package dev.fnc314.aijobtracker.backend.service

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Unit tests for [CompanyLogoFallback].
 */
public class CompanyLogoFallbackTest {
  /**
   * Verifies that a standard website URL with https and www is normalized to a Google S2 favicon URL.
   */
  @Test
  public fun `resolves fallback from website with scheme and www`() {
    val result = CompanyLogoFallback.resolveFallbackUrl(
      website = "https://www.dropbox.com/about",
      logoUrl = null,
    )
    assertEquals("https://www.google.com/s2/favicons?domain=dropbox.com&sz=128", result)
  }

  /**
   * Verifies that a Hunter.io logo URL is used when website is null or blank.
   */
  @Test
  public fun `resolves fallback from hunter logo url when website is absent`() {
    val result = CompanyLogoFallback.resolveFallbackUrl(
      website = "   ",
      logoUrl = "https://logos.hunter.io/dropbox.com",
    )
    assertEquals("https://www.google.com/s2/favicons?domain=dropbox.com&sz=128", result)
  }

  /**
   * Verifies that website takes precedence over logoUrl.
   */
  @Test
  public fun `website takes precedence over hunter logo url`() {
    val result = CompanyLogoFallback.resolveFallbackUrl(
      website = "http://stripe.com",
      logoUrl = "https://logos.hunter.io/other.com",
    )
    assertEquals("https://www.google.com/s2/favicons?domain=stripe.com&sz=128", result)
  }

  /**
   * Verifies that blank or invalid inputs return null.
   */
  @Test
  public fun `returns null for blank or invalid inputs`() {
    assertNull(CompanyLogoFallback.resolveFallbackUrl(website = null, logoUrl = null))
    assertNull(
      CompanyLogoFallback.resolveFallbackUrl(
        website = "not-a-domain",
        logoUrl = "https://example.com/logo.png",
      ),
    )
  }
}
