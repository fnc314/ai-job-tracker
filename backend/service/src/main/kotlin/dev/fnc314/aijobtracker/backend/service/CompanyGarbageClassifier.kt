package dev.fnc314.aijobtracker.backend.service

/**
 * Shared classification rules for identifying non-employer, artifact, and approved-deletion
 * company records during orphan audits and potential-company migrations.
 */
internal object CompanyGarbageClassifier {
  /** Company document IDs explicitly preserved during orphan audits and migrations. */
  internal val keepList: Set<String> = setOf("motorola-solutions")

  /** Legal entity suffixes flagged as unnormalized garbage during orphan company audits. */
  internal val auditCorporateSuffixes: List<String> = listOf(
    "KG", "GmbH", "LTD", "LTD.", "AB", "Co.", "BV", "B.V.", "LLP", "PVT",
  )

  /** Expanded corporate suffixes flagged during zero-application migration to `potentials`. */
  internal val migrationCorporateSuffixes: List<String> = auditCorporateSuffixes + listOf(
    "AG", "S.A.", "S.A. DE C.V.", "INC.", "INC", "LLC", "PRIVATE LIMITED", "PRIVATE",
    "UNLIMITED", "CORPORATION", "CORP",
  )

  /** Pre-approved company document IDs slated for deletion during zero-application migration. */
  internal val approvedDeleteIds: Set<String> = setOf(
    "bof-careers", "getpowerplay-talent", "hrtx", "indihire-consultants",
    "info-test-productteam", "jobgether", "jobs-for-humanity", "jobsbridge",
    "m365connect", "m365consult", "referrals-only", "teamquest", "testingxperts",
    "upcruit", "f5-hiring-solutions-f5-global-talent", "peoplemorepl",
    "wealth-india-financial-services-pvt", "spadeworxsoftwareservicesinc",
    "mdtkangaroo", "cshark", "cosmo", "benovymed-healthcare-private",
    "capgemini", "cognizant", "mantech", "neoris", "ust",
    "innominds-software", "tekmindz", "elwood-roberts", "globalxperts",
    "geocomply-geotech-hub-vietnam", "hiberuspoland",
    "reliable-software-resources", "sri-tech-solutions",
    "sh-square-consultants", "sigma-embedded-engineering",
    "bickham-services-unlimited", "blue-cloud-softech-solutions",
    "brillfy-technology", "cloud-counselage-pvt", "damcosoft",
    "hawodtech-solutions", "krg-technology", "maven-workforce-private-limited",
    "nexora-technology-services-private-limited", "nextmind-solutions-private-limited",
    "r2-technologies", "scadea-solutions", "t-d-newton-associates",
    "technogen", "touchtunes-interactive-networks", "marriott-hotels-resorts",
    "moveo-srl", "spaggetti-limited", "hipster-private-limited",
    "grant-thornton-bharat-llp", "deutsche-telekom-ag", "f-hoffmann-la-roche-ag",
    "nova-solution-systems-s-de-c-v", "ccs", "inent",
    "arohana-tech-solutions-private-limited",
    "acquia", "acuitymd", "anduril-industries", "appmysite", "archer",
    "atimi", "awear-ai", "banorte", "baxter", "celonis",
    "cityflo", "elevance-health", "fever", "gong-io", "hdfc-bank",
    "inpost", "iqronix", "irium", "ivanti", "nabors",
    "neemtree", "playstudios", "procore", "renesas-electronics", "shift-robotics",
    "ajaib", "allegro", "alpha-sense", "amura-health", "bees",
    "bilt", "bluestone", "cadence", "cambridge-mobile-telematics", "candyspace",
    "diconium", "digitalforms", "e-pro", "elevus", "emergesoft",
    "etteplan", "exaze", "exotec", "fellows-team", "get-my-parking",
    "imprint", "ion", "knot", "littlebird", "methods",
    "out-blue", "panerabread", "parloa", "pax8inc", "photon",
    "pointr", "purple-drive", "revyl", "rogo", "scout",
    "scrabble-jigsaw", "servicetitan", "sicpa", "sinix", "skydio",
    "solera", "spruceid", "stem-expert", "strive", "sysmind",
    "taktile", "tectammina", "economist", "education-university-hong-kong", "trakd",
    "transreach", "veepee", "verkada", "virtru", "yellowipe",
    "yokogawa", "yora-sigma",
    "john-lewis", "john-lewis-partnership",
    "archer56", "veepee-ad", "nabors-industries", "atimi-software",
  )

  private val nonEmployerKeywords: Set<String> = setOf(
    "recruit", "recruitment", "staffing", "placements",
    "career poster", "career guidant", "talent acquisition",
    "human resources", "hr department", "hr team",
  )

  private val keywordReasons: List<Pair<String, String>> = listOf(
    "career poster" to "Job board artifact",
    "career guidant" to "Job board artifact",
    "consulting" to "Consulting firm",
    "consultancy" to "Consulting firm",
    "search" to "Search firm",
    "agency" to "Agency",
    "creative" to "Creative agency",
    "professional" to "Professional services",
  )

  private val suffixReasons: List<Pair<String, String>> = listOf(
    "group" to "Group suffix",
    "technologies" to "Technologies suffix",
    "services" to "Services suffix",
    "solutions" to "Solutions suffix",
    "systems" to "Systems suffix",
    "global" to "Global suffix",
    "international" to "International suffix",
  )

  private val urlPattern = Regex(".*\\.(com|org|net).*", RegexOption.IGNORE_CASE)
  private val hashPattern = Regex("^[0-9a-f]{16,}$", RegexOption.IGNORE_CASE)
  private val numberSuffixPattern = Regex("^[a-z]+[0-9]$")
  private val fourDigitsPattern = Regex("[0-9]{4}")
  private val anonymousPostingPattern = Regex("major.*operator", RegexOption.IGNORE_CASE)

  /** Returns a human-readable garbage classification reason for [docId] and [name], or `null` if valid. */
  internal fun classifyGarbageReason(
    docId: String,
    name: String,
    corporateSuffixes: List<String>,
  ): String? {
    val nameLower = name.lowercase()
    return when {
      urlPattern.matches(name) -> {
        "URL"
      }

      hashPattern.matches(docId) -> {
        "Hash ID"
      }

      numberSuffixPattern.containsMatchIn(name) && !fourDigitsPattern.containsMatchIn(name) -> {
        "Number suffix"
      }

      nonEmployerKeywords.any { nameLower.contains(it) } -> {
        "Recruitment agency"
      }

      anonymousPostingPattern.containsMatchIn(nameLower) -> {
        "Anonymous posting"
      }

      corporateSuffixes.any { name.contains(it) } -> {
        "Corporate suffix"
      }

      else -> {
        keywordReasons.firstOrNull { (token, _) -> nameLower.contains(token) }?.second
          ?: suffixReasons.firstOrNull { (suffix, _) -> nameLower.endsWith(suffix) }?.second
      }
    }
  }
}
