package dev.fnc314.aijobtracker.backend.service

/**
 * Resolves a reliable PNG fallback logo URL for a company using Google's favicon service.
 */
public object CompanyLogoFallback {
  private const val FAVICON_BASE_URL: String = "https://www.google.com/s2/favicons"
  private const val FAVICON_SIZE: Int = 128
  private const val HUNTER_HOST: String = "logos.hunter.io"

  /**
   * Resolves a Google S2 favicon URL (`image/png`) from [website] or a Hunter.io [logoUrl].
   *
   * @param website The company's primary website URL or domain.
   * @param logoUrl The company's primary logo URL (used if [website] is absent).
   * @return A `https://www.google.com/s2/favicons?domain=<domain>&sz=128` URL, or `null` if no valid domain is found.
   */
  public fun resolveFallbackUrl(website: String?, logoUrl: String?): String? {
    val domain = extractDomain(website) ?: extractHunterDomain(logoUrl) ?: return null
    return "$FAVICON_BASE_URL?domain=$domain&sz=$FAVICON_SIZE"
  }

  private fun extractDomain(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) {
      return null
    }
    val withoutScheme = trimmed
      .removePrefix("https://")
      .removePrefix("http://")
      .substringBefore('/')
      .substringBefore('?')
      .substringBefore('#')
      .substringBefore(':')
      .removePrefix("www.")
      .lowercase()
    return withoutScheme.takeIf { it.contains('.') && !it.contains(' ') }
  }

  private fun extractHunterDomain(logoUrl: String?): String? {
    val trimmed = logoUrl?.trim().orEmpty()
    if (trimmed.isEmpty()) {
      return null
    }
    val withoutScheme = trimmed
      .removePrefix("https://")
      .removePrefix("http://")
    if (!withoutScheme.startsWith("$HUNTER_HOST/")) {
      return null
    }
    val domain = withoutScheme
      .removePrefix("$HUNTER_HOST/")
      .substringBefore('/')
      .substringBefore('?')
      .substringBefore('#')
      .removePrefix("www.")
      .lowercase()
    return domain.takeIf { it.contains('.') && !it.contains(' ') }
  }
}
