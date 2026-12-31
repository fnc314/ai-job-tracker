package dev.fnc314.aijobtracker.backend.enrichment

import java.util.Locale

/**
 * Resolves a company's canonical prominent brand color hex (e.g. `#1E3A8A`) for Typst CV and
 * cover letter theming, persisting or honoring an existing Firestore `companies/{id}.prominentColor`.
 */
public object BrandColorResolver {
  /** Default accessible navy brand color matching `templates/typst/tokens.typ`. */
  public const val DEFAULT_PROMINENT_COLOR: String = "#1E3A8A"

  private val hexColorRegex: Regex = Regex("^#[0-9A-Fa-f]{6}$")

  private val knownBrandColors: Map<String, String> = mapOf(
    "airbnb" to "#FF5A5F",
    "amazon" to "#FF9900",
    "anthropic" to "#D97757",
    "apple" to "#1D1D1F",
    "atlassian" to "#0052CC",
    "block" to "#006AFF",
    "capital-one" to "#004977",
    "cloudflare" to "#F38020",
    "coinbase" to "#0052FF",
    "datadog" to "#632CA6",
    "discord" to "#5865F2",
    "doordash" to "#FF3008",
    "dropbox" to "#0061FF",
    "duolingo" to "#58CC02",
    "figma" to "#A259FF",
    "github" to "#24292F",
    "google" to "#4285F4",
    "instacart" to "#003D29",
    "intuit" to "#365EBF",
    "jpmorgan-chase" to "#117ACA",
    "linear" to "#5E6AD2",
    "linkedin" to "#0A66C2",
    "lyft" to "#FF00BF",
    "meta" to "#0668E1",
    "microsoft" to "#0078D4",
    "netflix" to "#E50914",
    "nvidia" to "#76B900",
    "openai" to "#10A37F",
    "paypal" to "#003087",
    "pinterest" to "#E60023",
    "pnc" to "#F58025",
    "qualcomm" to "#3253DC",
    "reddit" to "#FF4500",
    "robinhood" to "#00C805",
    "salesforce" to "#00A1E0",
    "shopify" to "#008060",
    "slack" to "#4A154B",
    "snap" to "#FFFC00",
    "spotify" to "#1DB954",
    "square" to "#006AFF",
    "stripe" to "#635BFF",
    "toast" to "#FF4C00",
    "uber" to "#000000",
    "vercel" to "#000000",
    "walmart" to "#0071CE",
  )

  /**
   * Normalizes a candidate hex color string to uppercase `#RRGGBB` format, or returns `null` if invalid.
   *
   * @param rawHex Candidate hex string with or without leading `#`.
   * @return Validated `#RRGGBB` string or `null`.
   */
  public fun normalizeHex(rawHex: String?): String? {
    val trimmed = rawHex?.trim().orEmpty()
    if (trimmed.isEmpty()) {
      return null
    }
    val withHash = if (trimmed.startsWith("#")) {
      trimmed
    } else {
      "#$trimmed"
    }
    return if (hexColorRegex.matches(withHash)) {
      withHash.uppercase(Locale.US)
    } else {
      null
    }
  }

  /**
   * Resolves the prominent brand color for [companyName], preferring a valid [persistedColor]
   * from Firestore `companies/{id}.prominentColor`, then known brand palettes, and finally
   * [DEFAULT_PROMINENT_COLOR].
   *
   * @param companyName Target employer display name or slug.
   * @param persistedColor Optional hex color already persisted on the Firestore company document.
   * @return Canonical `#RRGGBB` hex color string.
   */
  public fun resolve(companyName: String, persistedColor: String? = null): String {
    normalizeHex(persistedColor)?.let { return it }
    val slug = companyName
      .trim()
      .lowercase(Locale.US)
      .replace(Regex("[^a-z0-9]+"), "-")
      .trim('-')
    knownBrandColors[slug]?.let { return it }
    val matchingKey = knownBrandColors.keys.firstOrNull { key ->
      slug.startsWith("$key-") || slug.endsWith("-$key")
    }
    return matchingKey?.let { knownBrandColors[it] } ?: DEFAULT_PROMINENT_COLOR
  }
}
