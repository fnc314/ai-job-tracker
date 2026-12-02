package dev.fnc314.aijobtracker.backend.ranking

import kotlinx.serialization.json.Json

/**
 * Unified deterministic job fit scorer.
 *
 * Combines keyword-based dimension scoring with role-level detection,
 * sector alignment, location scoring, calibration rules, and deal-breaker penalties.
 * Absorbs all rules from the former FitEvaluator.
 *
 * Scoring pipeline:
 * 1. Keyword dimension scoring (Technical/Experience/Behavioral/Career)
 * 2. Role-level detection bonuses
 * 3. Sector alignment bonuses
 * 4. Location scoring bonuses
 * 5. Calibration caps and overrides
 * 6. Deal-breaker penalties
 * 7. Verdict band assignment
 */
public object RankScorer {

    private const val KEYWORD_SATURATION_RATIO: Double = 0.3
    private const val HEADER_SCAN_LINE_LIMIT: Int = 10
    private const val ROLE_BONUS_PRINCIPAL_ANDROID: Int = 15
    private const val ROLE_BONUS_SENIOR_ANDROID: Int = 10
    private const val ROLE_BONUS_MOBILE: Int = 5
    private const val SECTOR_FINSERV_BONUS: Int = 5
    private const val CALIBRATION_CAPITAL_ONE_OVERRIDE: Int = 95
    private const val CALIBRATION_LOW_CONVERSION_CAP: Int = 75
    private const val PENALTY_HYBRID_ONLY: Int = 30
    private const val PENALTY_CONSULTING: Int = 25
    private const val PENALTY_PEOPLE_MANAGEMENT: Int = 20
    private const val WEAK_TECH_PENALTY_PER_MATCH: Int = 10
    private const val VERDICT_STRONG_FIT: Int = 85
    private const val VERDICT_GOOD_FIT: Int = 70
    private const val VERDICT_MODERATE_FIT: Int = 55
    private const val VERDICT_WEAK_FIT: Int = 40
    private const val DIMENSION_STRENGTH_THRESHOLD: Int = 60

    // === Keyword Lists ===

    /**
     * Primary technical keywords with highest scoring affinity for mobile architecture and Kotlin roles.
     */
    public val STRONG_TECH_KEYWORDS: List<String> = listOf(
        "kotlin", "android", "jetpack compose", "kmp", "kotlin multiplatform",
        "gradle", "mobile architecture", "mobile architect", "devex",
        "technical leadership", "staff", "principal", "tech lead",
        "mobile payments", "fido", "mfa", "samsung knox",
        "ci/cd", "jenkins", "github actions", "fastlane",
        "clean architecture", "mvi", "coroutines", "flow",
    )

    /**
     * Secondary technical keywords providing moderate positive scoring weight.
     */
    public val MODERATE_TECH_KEYWORDS: List<String> = listOf(
        "react native", "firebase", "gcp", "google cloud",
        "javascript", "typescript", "web development",
        "security", "authentication",
    )

    /**
     * Peripheral technical keywords with lower positive scoring weight.
     */
    public val WEAK_TECH_KEYWORDS: List<String> = listOf(
        "swift", "objective-c", "ios", "embedded", "data engineering",
        "flutter", "dart",
    )

    /**
     * Experience and enterprise leadership keywords representing senior and staff-level scale.
     */
    public val EXPERIENCE_KEYWORDS: List<String> = listOf(
        "enterprise", "financial services", "fintech", "finserv",
        "banking", "payments", "mobile banking",
        "large scale", "scale", "3m+", "10m+", "millions",
        "modular", "multi-module", "build optimization",
        "technical debt", "refactor", "migration",
        "mentoring", "mentorship", "team lead", "architect",
        "cross-functional", "stakeholder",
    )

    /**
     * Behavioral and culture traits representing ownership, best-practice default, and engineering discipline.
     */
    public val BEHAVIORAL_KEYWORDS: List<String> = listOf(
        "best practice", "standard", "process", "governance",
        "documentation", "knowledge sharing",
        "autonomous", "independent", "ownership",
        "modernization", "transformation", "redesign",
        "developer experience", "devex", "tooling",
    )

    /**
     * Career aspirations and domain targeting keywords matching the candidate profile.
     */
    public val CAREER_KEYWORDS: List<String> = listOf(
        "staff", "principal", "lead architect", "mobile architect",
        "technical strategy", "technical direction",
        "fintech", "finserv", "financial services", "banking",
        "remote", "pittsburgh",
        "modernization", "platform",
    )

    // === Deal Breakers ===

    private val DEAL_BREAKERS: Map<String, List<String>> = mapOf(
        "consulting" to listOf(
            "consulting", "consultant", "consultancy", "management consulting",
            "staffing agency", "staff augmentation",
        ),
        "hybrid_stack" to listOf(
            "react native", "flutter", "hybrid mobile", "cross-platform framework",
        ),
        "people_management" to listOf(
            // Strict keywords only — terms that explicitly imply managing people.
            // "Thought leader", "technical anchor", "drives integration projects" are NOT
            // people management — they describe technical influence and IC leadership.
            "people manager", "people management", "direct reports", "direct-reports",
            "managerial responsibility", "managerial responsibilities", "managerial role",
            "vp of engineering", "engineering manager", "director of engineering",
            "head of engineering", "cto", "cfo",
        ),
    )

    // === Sector Keywords ===

    private val FINSERV_KEYWORDS: List<String> = listOf(
        "bank", "capital one", "pnc", "financial", "fintech", "payment",
        "chase", "coinbase", "robinhood", "stripe", "block",
    )

    // === Role Level Keywords ===

    private val PRINCIPAL_STAFF_KEYWORDS: List<String> = listOf(
        "principal", "staff", "architect", "lead", "director", "head",
    )
    private val SENIOR_KEYWORDS: List<String> = listOf(
        "senior", "sr", "engineer 4", "iv", "level 5",
    )

    // === Core Scoring Functions ===

    /**
     * Score a dimension based on keyword matches in the job text.
     * Normalizes to 0-100, capped at keyword_count * 0.3 threshold.
     */
    public fun scoreDimension(text: String, keywords: List<String>): Int {
        if (keywords.isEmpty() || text.isBlank()) {
            return 0
        }
        val textLower = text.lowercase()
        val matches = keywords.count { kw -> kw.lowercase() in textLower }
        val score = (matches / maxOf(keywords.size * KEYWORD_SATURATION_RATIO, 1.0)).coerceAtMost(1.0)
        return (score * 100).toInt()
    }

    /**
     * Check for deal-breaker patterns in the job text.
     * Returns a list of deal-breaker category names found.
     */
    public fun checkDealBreakers(text: String): List<String> {
        val textLower = text.lowercase()
        val found = mutableListOf<String>()
        for ((category, patterns) in DEAL_BREAKERS) {
            for (pattern in patterns) {
                if (pattern.lowercase() in textLower) {
                    found.add(category)
                    break
                }
            }
        }
        return found
    }

    /**
     * Try to extract company, role, and location from job text.
     * Looks for `Company:` / `Location:` headers as well as "Role at Company" or
     * "Company - Role" patterns in the first 10 lines.
     */
    public fun extractJobInfo(text: String): JobInfo {
        var company = ""
        var role = ""
        var location = ""
        val lines = text.trim().split("\n")
            .take(HEADER_SCAN_LINE_LIMIT)
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        for (stripped in lines) {
            val parsed = parseJobInfoLine(stripped)
            company = company.ifEmpty { parsed.company }
            role = role.ifEmpty { parsed.role }
            location = location.ifEmpty { parsed.location }
            if (company.isNotEmpty() && role.isNotEmpty() && location.isNotEmpty()) break
        }
        if (role.isEmpty() && company.isNotEmpty()) {
            role = lines.firstOrNull {
                !it.startsWith("Company:", ignoreCase = true) && !it.startsWith("Location:", ignoreCase = true)
            }.orEmpty()
        }
        return JobInfo(company, role, location)
    }

    private fun parseJobInfoLine(line: String): JobInfo = when {
        line.startsWith("Company:", ignoreCase = true) -> JobInfo(company = line.substringAfter(":").trim())
        line.startsWith("Location:", ignoreCase = true) -> JobInfo(location = line.substringAfter(":").trim())
        else -> parseRoleCompanyLine(line)?.let { (role, company) -> JobInfo(company = company, role = role) } ?: JobInfo()
    }

    private fun parseRoleCompanyLine(stripped: String): Pair<String, String>? = when {
        " at " in stripped -> {
            val parts = stripped.split(" at ", limit = 2)
            parts[0].trim() to parts[1].trim()
        }
        " - " in stripped -> {
            val parts = stripped.split(" - ", limit = 2)
            parts[1].trim() to parts[0].trim()
        }
        else -> null
    }

    // === Role-Level Detection (from FitEvaluator) ===

    /**
     * Detect role level and return a score bonus.
     * +15 for principal/staff + Android, +10 for senior + Android, +5 for mobile only.
     */
    public fun detectRoleLevelBonus(role: String, description: String): Int {
        val roleLower = role.lowercase()
        val descLower = description.lowercase()
        val isPrincipalStaff = PRINCIPAL_STAFF_KEYWORDS.any { it in roleLower }
        val isSenior = SENIOR_KEYWORDS.any { it in roleLower }
        val isAndroid = "android" in roleLower || "android" in descLower
        val isMobile = "mobile" in roleLower || isAndroid

        return when {
            isPrincipalStaff && isAndroid -> ROLE_BONUS_PRINCIPAL_ANDROID
            isSenior && isAndroid -> ROLE_BONUS_SENIOR_ANDROID
            isMobile -> ROLE_BONUS_MOBILE
            else -> 0
        }
    }

    // === Sector Alignment (from FitEvaluator) ===

    /**
     * Check sector alignment and return a score bonus.
     * +5 for FinTech/FinServ keywords in company name or description.
     */
    public fun detectSectorBonus(company: String, description: String): Int {
        val companyLower = company.lowercase()
        val descLower = description.lowercase()
        return if (FINSERV_KEYWORDS.any { it in companyLower || it in descLower }) {
            SECTOR_FINSERV_BONUS
        } else {
            0
        }
    }

    // === Location Scoring (via multi-factor LocationScorer) ===

    /**
     * Evaluate location against [ScoringWeights.DEFAULT] using multi-factor [LocationScorer].
     *
     * Location misses never hard-veto a posting and are capped by `ScoringWeights.maxLocationPenalty`.
     * Returns a pair of (adjustment, status verdict).
     */
    public fun detectLocationBonus(location: String, role: String): Pair<Int, String> {
        val evaluated = LocationScorer.evaluate(
            locationHeader = location.takeIf { it.isNotBlank() },
            fullText = role,
            weights = ScoringWeights.DEFAULT,
        )
        return evaluated.points to evaluated.status
    }

    // === Calibration (from FitEvaluator) ===

    /**
     * Apply calibration rules to a score.
     * Override takes precedence over cap.
     */
    public fun applyCalibration(score: Int, company: String, role: String): Int {
        val companyLower = company.lowercase()
        val roleLower = role.lowercase()

        // Capital One Mobile Engineer 4 override
        if ("capital one" in companyLower && "mobile engineer 4" in roleLower) {
            return CALIBRATION_CAPITAL_ONE_OVERRIDE
        }

        // Check calibration rules by company slug
        val slug = companyLower
            .replace(Regex("(inc|llc|corp|company|ltd|the|of|and)\\b"), "")
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')

        val rule = CALIBRATION_RULES[slug]
        if (rule != null) {
            return when {
                rule.overrideScore != null -> rule.overrideScore
                rule.maxScore != null -> minOf(score, rule.maxScore)
                else -> score
            }
        }

        // Reddit and known low-conversion companies cap
        if ("reddit" in companyLower) {
            return minOf(score, CALIBRATION_LOW_CONVERSION_CAP)
        }
        if (listOf("playlist", "instacart", "sentilink", "ulta beauty", "thomson reuters", "eight sleep")
            .any { it in companyLower }
        ) {
            return minOf(score, CALIBRATION_LOW_CONVERSION_CAP)
        }

        return score
    }

    // === Deal-Breaker Penalties (from FitEvaluator) ===

    /**
     * Apply deal-breaker penalties based on role and description.
     * Returns the total penalty amount.
     */
    public fun calculateDealBreakerPenalties(role: String, description: String): Int {
        val roleLower = role.lowercase()
        val descLower = description.lowercase()
        var penalty = 0

        // Hybrid-only stack: React Native or Flutter without Android
        val isAndroid = "android" in roleLower || "android" in descLower
        val isHybridOnly = ("react native" in roleLower || "flutter" in roleLower) && !isAndroid
        if (isHybridOnly) {
            penalty -= PENALTY_HYBRID_ONLY
        }

        // Consulting
        if ("consulting" in roleLower || "consultant" in roleLower) {
            penalty -= PENALTY_CONSULTING
        }

        // Pure people management
        if ("engineering manager" in roleLower && "ic" !in roleLower && "technical" !in roleLower) {
            penalty -= PENALTY_PEOPLE_MANAGEMENT
        }

        return penalty
    }

    // === Full Evaluation ===

    /**
     * Evaluate a job description and return scoring results.
     *
     * @param text The full job description text.
     * @param weights Dynamic scoring weights configuration.
     * @return A [RankResult] with overall score, verdict, dimension scores, and analysis.
     */
    public fun evaluate(text: String, weights: ScoringWeights = ScoringWeights.DEFAULT): RankResult {
        weights.validate()

        val technicalScore = scoreDimension(text, STRONG_TECH_KEYWORDS)
        val experienceScore = scoreDimension(text, EXPERIENCE_KEYWORDS)
        val behavioralScore = scoreDimension(text, BEHAVIORAL_KEYWORDS)
        val careerScore = scoreDimension(text, CAREER_KEYWORDS)

        val weakMatches = WEAK_TECH_KEYWORDS.filter { kw -> kw.lowercase() in text.lowercase() }
        val adjustedTechnical = maxOf(0, technicalScore - weakMatches.size * WEAK_TECH_PENALTY_PER_MATCH)

        var overall = (
            adjustedTechnical * weights.dimensions.technical +
                experienceScore * weights.dimensions.experience +
                behavioralScore * weights.dimensions.behavioral +
                careerScore * weights.dimensions.career
            ).toInt()

        val jobInfo = extractJobInfo(text)
        overall += (detectRoleLevelBonus(jobInfo.role, text) * weights.multipliers.roleLevel).toInt()
        overall += (detectSectorBonus(jobInfo.company, text) * weights.multipliers.sector).toInt()

        val locationEval = LocationScorer.evaluate(
            locationHeader = jobInfo.location.takeIf { it.isNotBlank() },
            fullText = text,
            weights = weights,
        )
        overall += locationEval.points
        overall = applyCalibration(overall, jobInfo.company, jobInfo.role)

        val dealBreakers = checkDealBreakers(text)
        overall = (overall + calculateDealBreakerPenalties(jobInfo.role, text)).coerceIn(0, 100)

        val (strengths, gaps) = collectStrengthsAndGaps(
            adjustedTechnical = adjustedTechnical,
            experienceScore = experienceScore,
            behavioralScore = behavioralScore,
            careerScore = careerScore,
            weakMatches = weakMatches,
            locationEval = locationEval,
            jobInfo = jobInfo,
            dealBreakers = dealBreakers,
        )

        return RankResult(
            overall = overall,
            verdict = resolveVerdict(overall),
            technical = adjustedTechnical,
            experience = experienceScore,
            behavioral = behavioralScore,
            career = careerScore,
            dealBreakers = dealBreakers,
            strengths = strengths,
            gaps = gaps,
            company = jobInfo.company,
            role = jobInfo.role,
            locationVerdict = locationEval.status,
            location = locationEval,
        )
    }

    private fun resolveVerdict(overall: Int): String = when {
        overall >= VERDICT_STRONG_FIT -> "Strong Fit"
        overall >= VERDICT_GOOD_FIT -> "Good Fit"
        overall >= VERDICT_MODERATE_FIT -> "Moderate Fit"
        overall >= VERDICT_WEAK_FIT -> "Weak Fit"
        else -> "Poor Fit"
    }

    private fun collectStrengthsAndGaps(
        adjustedTechnical: Int,
        experienceScore: Int,
        behavioralScore: Int,
        careerScore: Int,
        weakMatches: List<String>,
        locationEval: LocationEvaluationResult,
        jobInfo: JobInfo,
        dealBreakers: List<String>,
    ): Pair<List<String>, List<String>> {
        val strengths = mutableListOf<String>()
        val gaps = mutableListOf<String>()

        if (adjustedTechnical >= DIMENSION_STRENGTH_THRESHOLD) {
            strengths.add("Strong technical alignment with Android/Kotlin expertise")
        } else {
            gaps.add("Limited technical keyword match — may not be Android-focused")
        }

        if (experienceScore >= DIMENSION_STRENGTH_THRESHOLD) {
            strengths.add("Experience requirements align with enterprise/mobile background")
        } else {
            gaps.add("Experience requirements may not match enterprise/mobile focus")
        }

        if (behavioralScore >= DIMENSION_STRENGTH_THRESHOLD) {
            strengths.add("Cultural fit — aligns with process-driven, autonomous work style")
        } else {
            gaps.add("Behavioral fit unclear — may not emphasize autonomy or process improvement")
        }

        if (careerScore >= DIMENSION_STRENGTH_THRESHOLD) {
            strengths.add("Career alignment — matches target role level and sector")
        } else {
            gaps.add("Career alignment weak — role level or sector may not match targets")
        }

        if (weakMatches.isNotEmpty()) {
            gaps.add("Weak-match technologies detected: ${weakMatches.joinToString(", ")}")
        }

        if (locationEval.points < 0) {
            val locTarget = jobInfo.location.ifBlank { locationEval.matchedDestination ?: locationEval.matchedState ?: "unspecified" }
            gaps.add("${locationEval.reason} (overridable via --ignore-location): $locTarget")
        }

        for (db in dealBreakers) {
            when (db) {
                "consulting" -> gaps.add("DEAL-BREAKER: appears to be a consulting role")
                "hybrid_stack" -> gaps.add("DEAL-BREAKER: primary focus on hybrid mobile stack (React Native/Flutter)")
                "people_management" -> gaps.add("DEAL-BREAKER: appears to be a people management role")
            }
        }

        return strengths to gaps
    }

    // === Output Formatting ===

    /**
     * Format results as a markdown summary.
     */
    public fun formatMarkdown(result: RankResult, trackerRecord: Map<String, Any>?): String {
        val lines = mutableListOf<String>()
        lines.add("## Job Fit Evaluation")
        lines.add("")

        if (result.company.isNotBlank() && result.role.isNotBlank()) {
            lines.add("**${result.company} — ${result.role}**")
            lines.add("")
        }

        lines.add("**Overall Score:** ${result.overall}/100 — ${result.verdict}")
        lines.add("")

        lines.add("### Dimension Scores")
        lines.add("")
        lines.add("- **Technical (30%):** ${result.technical}")
        lines.add("- **Experience (25%):** ${result.experience}")
        lines.add("- **Behavioral (15%):** ${result.behavioral}")
        lines.add("- **Career (30%):** ${result.career}")
        lines.add("")

        if (result.strengths.isNotEmpty()) {
            lines.add("### Strengths")
            lines.add("")
            for (s in result.strengths) {
                lines.add("- $s")
            }
            lines.add("")
        }

        if (result.gaps.isNotEmpty()) {
            lines.add("### Gaps & Concerns")
            lines.add("")
            for (g in result.gaps) {
                lines.add("- $g")
            }
            lines.add("")
        }

        if (trackerRecord != null) {
            lines.add("### Tracker Status")
            lines.add("")
            val appId = trackerRecord["id"]?.toString() ?: "unknown"
            val appStatus = trackerRecord["status"]?.toString() ?: "unknown"
            lines.add("This job already exists in the tracker: `$appId` (Status: $appStatus)")
            lines.add("")
        }

        return lines.joinToString("\n")
    }

    /**
     * Format results as JSON.
     */
    public fun formatJson(result: RankResult, trackerRecord: Map<String, Any>?): String {
        val json = Json { prettyPrint = true; encodeDefaults = true }
        return json.encodeToString(result)
    }
}
