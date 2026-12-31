package dev.fnc314.aijobtracker.frontend.core.data.model

import dev.fnc314.aijobtracker.frontend.core.data.util.InstantParser
import kotlin.time.Instant

/**
 * Type of employer application limit rule.
 */
public enum class ApplicationLimitKind {
  UNSPECIFIED,
  ROLLING_WINDOW,
  REJECTION_COOLDOWN,
  CONCURRENT_ACTIVE,
  CALENDAR_PERIOD,
  CUSTOM,
}

/**
 * Organizational scope to which an application limit rule applies.
 */
public enum class ApplicationLimitScope {
  UNSPECIFIED,
  COMPANY_WIDE,
  SAME_ROLE_FAMILY,
  SAME_TEAM,
  SAME_REQUISITION,
}

/**
 * Funnel event that triggers an application limit rule.
 */
public enum class ApplicationLimitTrigger {
  UNSPECIFIED,
  SUBMISSION,
  ANY_REJECTION,
  INTERVIEW_REJECTION,
}

/**
 * Strictness of an employer's application limit policy.
 */
public enum class PolicyEnforcement {
  UNSPECIFIED,
  HARD,
  SOFT,
  ADVISORY,
  UNKNOWN,
}

/**
 * Computed eligibility status for submitting a new application to an employer.
 */
public enum class EligibilityStatus {
  UNSPECIFIED,
  ELIGIBLE,
  LIMITED,
  COOLDOWN_ACTIVE,
  BLOCKED_CONCURRENT,
  UNKNOWN,
}

/**
 * Single composable application limit rule with explicit ascending [priority] precedence.
 *
 * @property kind Rule classification (e.g., [ApplicationLimitKind.ROLLING_WINDOW]).
 * @property maxApplications Maximum allowed applications within the window or active cap.
 * @property windowMonths Calendar months in the rolling/cooldown window.
 * @property windowDays Calendar days in the rolling/cooldown window.
 * @property scope Organizational scope of the rule.
 * @property trigger Funnel event that activates the rule.
 * @property description Human-readable rule summary.
 * @property priority Ascending precedence order (lower value = higher precedence).
 */
public data class ApplicationLimitRule(
  public val kind: ApplicationLimitKind = ApplicationLimitKind.UNSPECIFIED,
  public val maxApplications: Int? = null,
  public val windowMonths: Int? = null,
  public val windowDays: Int? = null,
  public val scope: ApplicationLimitScope = ApplicationLimitScope.UNSPECIFIED,
  public val trigger: ApplicationLimitTrigger = ApplicationLimitTrigger.UNSPECIFIED,
  public val description: String? = null,
  public val priority: Int = 0,
) {
  /** Factory helpers for [ApplicationLimitRule]. */
  public companion object {
    /**
     * Parses an [ApplicationLimitRule] from a Firestore/JSON map.
     */
    public fun fromMap(map: Map<*, *>): ApplicationLimitRule = ApplicationLimitRule(
      kind = parseEnum(map["kind"] as? String, ApplicationLimitKind.UNSPECIFIED),
      maxApplications = (map["maxApplications"] as? Number)?.toInt(),
      windowMonths = (map["windowMonths"] as? Number)?.toInt(),
      windowDays = (map["windowDays"] as? Number)?.toInt(),
      scope = parseEnum(map["scope"] as? String, ApplicationLimitScope.UNSPECIFIED),
      trigger = parseEnum(map["trigger"] as? String, ApplicationLimitTrigger.UNSPECIFIED),
      description = map["description"] as? String,
      priority = (map["priority"] as? Number)?.toInt() ?: 0,
    )
  }
}

/**
 * Employer application limit policy stored on `companies/{companyId}.applicationPolicy`.
 *
 * @property rules Ordered list of composable limit rules.
 * @property enforcement Policy strictness level.
 * @property rawPolicyText Verbatim policy text from the employer's career site or ATS.
 * @property sourceUrl Source URL where the policy was observed.
 * @property verifiedAt Timestamp when the policy was last verified.
 * @property notes Additional operator notes.
 */
public data class ApplicationPolicy(
  public val rules: List<ApplicationLimitRule> = emptyList(),
  public val enforcement: PolicyEnforcement = PolicyEnforcement.UNSPECIFIED,
  public val rawPolicyText: String? = null,
  public val sourceUrl: String? = null,
  public val verifiedAt: Instant? = null,
  public val notes: String? = null,
) {
  /** Factory helpers for [ApplicationLimitRule]. */
  public companion object {
    /**
     * Parses an [ApplicationPolicy] from a Firestore/JSON map, returning `null` if [map] is null.
     */
    public fun fromMap(map: Map<*, *>?): ApplicationPolicy? {
      if (map == null) {
        return null
      }
      val rules = (map["rules"] as? List<*>)
        ?.mapNotNull { it as? Map<*, *> }
        ?.map(ApplicationLimitRule::fromMap)
        .orEmpty()
      return ApplicationPolicy(
        rules = rules,
        enforcement = parseEnum(map["enforcement"] as? String, PolicyEnforcement.UNSPECIFIED),
        rawPolicyText = map["rawPolicyText"] as? String,
        sourceUrl = map["sourceUrl"] as? String,
        verifiedAt = map["verifiedAt"]?.let {
          InstantParser.parse(it).takeUnless { ts -> ts == Instant.DISTANT_PAST }
        },
        notes = map["notes"] as? String,
      )
    }
  }
}

/**
 * Derived application eligibility state stored in `companies/{companyId}.metrics.applicationEligibility`.
 *
 * @property status Overall eligibility classification.
 * @property isEligibleNow Whether a new company-wide application is currently permitted.
 * @property soonestEligibleAt Earliest timestamp when a blocked/limited slot reopens, if applicable.
 * @property usedSlots Number of counted submissions in the tightest active window.
 * @property maxSlots Maximum allowed submissions in the tightest active window.
 * @property remainingSlots Remaining available slots (`maxSlots - usedSlots`, floored at 0).
 * @property blockingRuleSummary Human-readable explanation of the active limit or cooldown.
 * @property verifiedSubmissionCount Count of `SUBMITTED` records corroborated by a confirmation email.
 * @property unverifiedSubmissionIds Application IDs lacking a corroborating confirmation email.
 * @property timestampMismatchIds Application IDs whose confirmation email timestamp fell outside the window.
 * @property evaluatedAt Timestamp when eligibility was last computed.
 */
public data class ApplicationEligibility(
  public val status: EligibilityStatus = EligibilityStatus.UNKNOWN,
  public val isEligibleNow: Boolean = true,
  public val soonestEligibleAt: Instant? = null,
  public val usedSlots: Int? = null,
  public val maxSlots: Int? = null,
  public val remainingSlots: Int? = null,
  public val blockingRuleSummary: String? = null,
  public val verifiedSubmissionCount: Int = 0,
  public val unverifiedSubmissionIds: List<String> = emptyList(),
  public val timestampMismatchIds: List<String> = emptyList(),
  public val evaluatedAt: Instant? = null,
) {
  /** Factory helpers for [ApplicationLimitRule]. */
  public companion object {
    /**
     * Parses an [ApplicationEligibility] from a Firestore/JSON map, returning `null` if [map] is null.
     */
    public fun fromMap(map: Map<*, *>?): ApplicationEligibility? {
      if (map == null) {
        return null
      }
      return ApplicationEligibility(
        status = parseEnum(map["status"] as? String, EligibilityStatus.UNKNOWN),
        isEligibleNow = (map["isEligibleNow"] as? Boolean) ?: true,
        soonestEligibleAt = map["soonestEligibleAt"]?.let {
          InstantParser.parse(it).takeUnless { ts -> ts == Instant.DISTANT_PAST }
        },
        usedSlots = (map["usedSlots"] as? Number)?.toInt(),
        maxSlots = (map["maxSlots"] as? Number)?.toInt(),
        remainingSlots = (map["remainingSlots"] as? Number)?.toInt(),
        blockingRuleSummary = map["blockingRuleSummary"] as? String,
        verifiedSubmissionCount = (map["verifiedSubmissionCount"] as? Number)?.toInt() ?: 0,
        unverifiedSubmissionIds = (map["unverifiedSubmissionIds"] as? List<*>)
          ?.filterIsInstance<String>()
          .orEmpty(),
        timestampMismatchIds = (map["timestampMismatchIds"] as? List<*>)
          ?.filterIsInstance<String>()
          .orEmpty(),
        evaluatedAt = map["evaluatedAt"]?.let {
          InstantParser.parse(it).takeUnless { ts -> ts == Instant.DISTANT_PAST }
        },
      )
    }
  }
}

private inline fun <reified E : Enum<E>> parseEnum(raw: String?, fallback: E): E {
  if (raw.isNullOrBlank()) {
    return fallback
  }
  return runCatching { enumValueOf<E>(raw.uppercase()) }.getOrDefault(fallback)
}
