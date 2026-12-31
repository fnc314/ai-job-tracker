package dev.fnc314.aijobtracker.backend.ranking

/**
 * Evaluates deal-breakers, deal-breaker score penalties, and weak-tech family penalties
 * using word-boundary matching and role-title vs. posting-body disambiguation.
 */
internal object DealBreakerEvaluator {
  private const val MAX_TITLE_FALLBACK_LENGTH: Int = 100
  private const val PENALTY_HYBRID_ONLY: Int = 30
  private const val PENALTY_CONSULTING: Int = 25
  private const val PENALTY_PEOPLE_MANAGEMENT: Int = 20

  private val ANDROID_CORE_KEYWORDS: List<String> = listOf("android", "kotlin")

  private val STRONG_NATIVE_ANDROID_CUES: List<String> = listOf(
    "android-first",
    "android sdk",
    "jetpack compose",
    "kotlin multiplatform",
    "kmp",
    "gradle",
  )

  private val HYBRID_STACK_KEYWORDS: List<String> = listOf(
    "react native",
    "flutter",
    "hybrid mobile",
    "cross-platform framework",
  )

  private val CONSULTING_ROLE_KEYWORDS: List<String> = listOf(
    "consulting",
    "consultant",
    "consultancy",
  )

  private val CONSULTING_BODY_KEYWORDS: List<String> = listOf(
    "management consulting",
    "staffing agency",
    "staff augmentation",
    "consulting firm",
    "consulting agency",
    "consultancy",
  )

  private val PEOPLE_MANAGEMENT_TITLE_KEYWORDS: List<String> = listOf(
    "engineering manager",
    "people manager",
    "director of engineering",
    "vp of engineering",
    "head of engineering",
    "cto",
    "cfo",
    "chief technology officer",
    "chief financial officer",
    "managerial role",
  )

  private val PEOPLE_MANAGEMENT_BODY_KEYWORDS: List<String> = listOf(
    "people manager",
    "people management",
    "direct reports",
    "direct-reports",
    "managerial responsibility",
    "managerial responsibilities",
    "managerial role",
  )

  private val PEOPLE_MANAGEMENT_NEGATIONS: List<Regex> = listOf(
    Regex("""\b(?:no|without|zero)\s+direct[\s-]reports\b""", RegexOption.IGNORE_CASE),
    Regex("""\bnot\s+a\s+people\s+manag(?:er|ement)\b""", RegexOption.IGNORE_CASE),
    Regex("""\bnon[\s-]people\s+management\b""", RegexOption.IGNORE_CASE),
  )

  private val IC_ROLE_EXCEPTIONS: List<String> = listOf(
    "ic",
    "individual contributor",
    "technical",
  )

  private val WEAK_TECH_FAMILIES: List<Pair<String, List<String>>> = listOf(
    "ios/swift" to listOf("ios", "swift", "objective-c"),
    "flutter/dart" to listOf("flutter", "dart"),
    "embedded systems" to listOf("embedded systems", "firmware"),
    "data engineering" to listOf("data engineering"),
  )

  /** Returns `true` if either [role] or [text] mentions core Android or Kotlin keywords. */
  internal fun isAndroidOrKotlinMentioned(role: String, text: String): Boolean =
    KeywordMatcher.containsAny(role, ANDROID_CORE_KEYWORDS) ||
      KeywordMatcher.containsAny(text, ANDROID_CORE_KEYWORDS)

  /** Returns `true` when [role] and [text] indicate a primarily native Android engineering role. */
  internal fun isAndroidPrimaryRole(role: String, text: String): Boolean {
    val roleHasAndroid = KeywordMatcher.containsAny(role, ANDROID_CORE_KEYWORDS)
    val roleHasHybrid = KeywordMatcher.containsAny(role, HYBRID_STACK_KEYWORDS)
    if (roleHasAndroid && !roleHasHybrid) {
      return true
    }
    if (roleHasHybrid) {
      return false
    }

    val roleHasWeakTech = WEAK_TECH_FAMILIES.any { (_, kws) -> KeywordMatcher.containsAny(role, kws) }
    if (roleHasWeakTech) {
      return false
    }

    return hasStrongNativeAndroidBody(text) ||
      (KeywordMatcher.containsKeyword(text, "android") && !KeywordMatcher.containsAny(text, HYBRID_STACK_KEYWORDS))
  }

  /** Identifies non-Android weak-fit technology families referenced in [text] for non-Android-primary roles. */
  internal fun detectWeakTechFamilies(role: String, text: String): List<String> {
    if (isAndroidPrimaryRole(role, text)) {
      return emptyList()
    }
    return WEAK_TECH_FAMILIES
      .filter { (_, keywords) -> KeywordMatcher.containsAny(text, keywords) }
      .map { (family, _) -> family }
  }

  /** Returns `true` if [role] denotes a people-management title without explicit IC exceptions. */
  internal fun isPeopleManagementTitle(role: String): Boolean {
    if (role.isBlank()) {
      return false
    }
    if (KeywordMatcher.containsAny(role, IC_ROLE_EXCEPTIONS)) {
      return false
    }
    return KeywordMatcher.containsAny(role, PEOPLE_MANAGEMENT_TITLE_KEYWORDS)
  }

  /** Detects deal-breaker flags (`consulting`, `hybrid_stack`, `people_management`) in [text] and [role]. */
  internal fun checkDealBreakers(text: String, role: String = ""): List<String> {
    if (text.isBlank()) {
      return emptyList()
    }
    val effectiveRole = role.ifBlank { JobInfoExtractor.extract(text).role }
    val titleCandidate = effectiveRole.ifBlank { firstTitleLikeLine(text) }

    val found = mutableListOf<String>()
    if (isConsultingDealBreaker(titleCandidate, text)) {
      found.add("consulting")
    }
    if (isHybridStackDealBreaker(titleCandidate, text)) {
      found.add("hybrid_stack")
    }
    if (isPeopleManagementDealBreaker(titleCandidate, text)) {
      found.add("people_management")
    }
    return found
  }

  /** Computes cumulative negative score penalties for hybrid-only, consulting, or management roles. */
  internal fun calculatePenalties(role: String, description: String): Int {
    var penalty = 0
    if (isHybridOnlyPenalty(role, description)) {
      penalty -= PENALTY_HYBRID_ONLY
    }
    if (KeywordMatcher.containsAny(role, CONSULTING_ROLE_KEYWORDS) ||
      KeywordMatcher.containsAny(description, CONSULTING_BODY_KEYWORDS)
    ) {
      penalty -= PENALTY_CONSULTING
    }
    if (isPeopleManagementTitle(role)) {
      penalty -= PENALTY_PEOPLE_MANAGEMENT
    }
    return penalty
  }

  private fun isConsultingDealBreaker(title: String, text: String): Boolean =
    KeywordMatcher.containsAny(title, CONSULTING_ROLE_KEYWORDS) ||
      KeywordMatcher.containsAny(text, CONSULTING_BODY_KEYWORDS)

  private fun isHybridStackDealBreaker(title: String, text: String): Boolean {
    val titleHasAndroid = KeywordMatcher.containsAny(title, ANDROID_CORE_KEYWORDS)
    val titleHasHybrid = KeywordMatcher.containsAny(title, HYBRID_STACK_KEYWORDS)
    if (titleHasHybrid && !titleHasAndroid) {
      return true
    }
    if (titleHasAndroid) {
      return false
    }

    return KeywordMatcher.containsAny(text, HYBRID_STACK_KEYWORDS) && !hasStrongNativeAndroidBody(text)
  }

  private fun isHybridOnlyPenalty(role: String, description: String): Boolean {
    val roleHasHybrid = KeywordMatcher.containsAny(role, HYBRID_STACK_KEYWORDS)
    val roleHasAndroid = KeywordMatcher.containsAny(role, ANDROID_CORE_KEYWORDS)
    if (roleHasHybrid && !roleHasAndroid) {
      return true
    }
    if (role.isNotBlank()) {
      return false
    }
    return KeywordMatcher.containsAny(description, HYBRID_STACK_KEYWORDS) &&
      !hasStrongNativeAndroidBody(description)
  }

  private fun isPeopleManagementDealBreaker(title: String, text: String): Boolean {
    if (isPeopleManagementTitle(title)) {
      return true
    }
    val hasBodyCue = KeywordMatcher.containsAny(text, PEOPLE_MANAGEMENT_BODY_KEYWORDS)
    if (!hasBodyCue) {
      return false
    }
    return PEOPLE_MANAGEMENT_NEGATIONS.none { it.containsMatchIn(text) }
  }

  private fun hasStrongNativeAndroidBody(text: String): Boolean {
    val hasAndroidAndKotlin = KeywordMatcher.containsKeyword(text, "android") &&
      KeywordMatcher.containsKeyword(text, "kotlin")
    return hasAndroidAndKotlin || KeywordMatcher.containsAny(text, STRONG_NATIVE_ANDROID_CUES)
  }

  private fun firstTitleLikeLine(text: String): String {
    val first = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
    return if (first.length <= MAX_TITLE_FALLBACK_LENGTH) {
      first
    } else {
      ""
    }
  }
}
