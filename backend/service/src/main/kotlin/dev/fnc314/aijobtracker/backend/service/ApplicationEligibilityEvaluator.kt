package dev.fnc314.aijobtracker.backend.service

import dev.fnc314.aijobtracker.records.ApplicationEligibility
import dev.fnc314.aijobtracker.records.ApplicationLimitKind
import dev.fnc314.aijobtracker.records.ApplicationLimitRule
import dev.fnc314.aijobtracker.records.ApplicationLimitScope
import dev.fnc314.aijobtracker.records.ApplicationLimitTrigger
import dev.fnc314.aijobtracker.records.ApplicationPolicy
import dev.fnc314.aijobtracker.records.EligibilityStatus
import dev.fnc314.aijobtracker.records.PolicyEnforcement
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Date
import java.util.Locale
import com.google.cloud.Timestamp as FirestoreTimestamp
import com.google.protobuf.Timestamp as ProtoTimestamp

/**
 * Evaluates company [ApplicationPolicy] limits and cooldown rules against tracked applications
 * to produce an [ApplicationEligibility] snapshot.
 */
internal object ApplicationEligibilityEvaluator {
  private val qualifyingStatuses = setOf("SUBMITTED", "INTERVIEWING", "OFFER", "REJECTED")
  private val interviewStatuses = setOf("INTERVIEWING", "INTERVIEW", "RECRUITER_SCREENED")

  /** Computes [ApplicationEligibility] for [applications] under [policy] at instant [now]. */
  internal fun evaluate(
    policy: ApplicationPolicy?,
    applications: List<Map<String, Any?>>,
    now: Instant,
  ): ApplicationEligibility {
    val builder = ApplicationEligibility.newBuilder()
      .setEvaluatedAt(now.toProtoTimestamp())
      .setIsEligibleNow(true)

    if (policy == null || policy.rulesCount == 0) {
      return builder.setStatus(EligibilityStatus.ELIGIBILITY_STATUS_UNKNOWN).build()
    }

    val activeRules = mutableListOf<ActiveRule>()
    val quotaEvaluations = mutableListOf<QuotaEvaluation>()
    evaluatePolicyRules(policy, applications, now, quotaEvaluations, activeRules)

    val hardBlocks = activeRules.filter(ActiveRule::isHardBlock)
    val hasLimitedRule = activeRules.any { !it.isHardBlock }
    val status = when {
      hardBlocks.any(ActiveRule::isConcurrent) -> EligibilityStatus.BLOCKED_CONCURRENT
      hardBlocks.isNotEmpty() -> EligibilityStatus.COOLDOWN_ACTIVE
      hasLimitedRule -> EligibilityStatus.LIMITED
      else -> EligibilityStatus.ELIGIBLE
    }
    builder.setStatus(status)
    builder.setIsEligibleNow(hardBlocks.isEmpty())

    activeRules.mapNotNull(ActiveRule::eligibleAt).maxOrNull()?.let { eligibleAt ->
      builder.setSoonestEligibleAt(eligibleAt.toProtoTimestamp())
    }

    quotaEvaluations.minWithOrNull(
      compareBy<QuotaEvaluation> { it.remainingSlots }.thenBy { it.priority },
    )?.let { tightest ->
      builder.setUsedSlots(tightest.usedSlots)
      builder.setMaxSlots(tightest.maxSlots)
      builder.setRemainingSlots(tightest.remainingSlots)
    }

    if (activeRules.isNotEmpty()) {
      builder.setBlockingRuleSummary(
        activeRules.sortedBy { it.rule.priority }.joinToString("; ") { active ->
          val description = active.rule.description.takeIf(String::isNotBlank)
            ?: active.rule.kind.name
          "${active.rule.priority}: $description"
        },
      )
    }

    return builder.build()
  }

  private fun evaluatePolicyRules(
    policy: ApplicationPolicy,
    applications: List<Map<String, Any?>>,
    now: Instant,
    quotaEvaluations: MutableList<QuotaEvaluation>,
    activeRules: MutableList<ActiveRule>,
  ) {
    val qualifyingApplications = applications.filter(::isQualifyingSubmission)
    val submissionInstants = qualifyingApplications.map { application ->
      submissionInstant(application) ?: now
    }

    for (rule in policy.rulesList.sortedBy { it.priority }) {
      when (rule.kind) {
        ApplicationLimitKind.ROLLING_WINDOW -> {
          evaluateRollingWindow(
            rule,
            submissionInstants,
            now,
            policy.enforcement,
            quotaEvaluations,
            activeRules,
          )
        }

        ApplicationLimitKind.REJECTION_COOLDOWN -> {
          evaluateRejectionCooldown(
            rule,
            qualifyingApplications,
            now,
            policy.enforcement,
            activeRules,
          )
        }

        ApplicationLimitKind.CONCURRENT_ACTIVE -> {
          evaluateConcurrentActive(
            rule,
            qualifyingApplications,
            policy.enforcement,
            quotaEvaluations,
            activeRules,
          )
        }

        ApplicationLimitKind.CALENDAR_PERIOD -> {
          evaluateCalendarPeriod(
            rule,
            submissionInstants,
            now,
            policy.enforcement,
            quotaEvaluations,
            activeRules,
          )
        }

        ApplicationLimitKind.CUSTOM -> {
          activeRules.add(
            ActiveRule(rule, eligibleAt = null, isConcurrent = false, isHardBlock = false),
          )
        }

        ApplicationLimitKind.APPLICATION_LIMIT_KIND_UNSPECIFIED,
        ApplicationLimitKind.UNRECOGNIZED,
        null,
        -> {
          // No eligibility rule to evaluate for unspecified/unrecognized kinds.
        }
      }
    }
  }

  /** Returns `true` if [application] represents a qualifying submitted or post-submission application. */
  internal fun isQualifyingSubmission(application: Map<String, Any?>): Boolean {
    val status = (application["status"] as? String)?.trim()?.uppercase(Locale.ROOT).orEmpty()
    if (status !in qualifyingStatuses) {
      return false
    }
    return status == "SUBMITTED" || hasSubmissionEvidence(application)
  }

  /** Resolves the effective submission timestamp for [application], falling back to its `date` field. */
  internal fun submissionInstant(application: Map<String, Any?>): Instant? =
    explicitSubmissionInstant(application) ?: parseInstant(application["date"])

  /** Extracts an explicit submission confirmation timestamp from [application], if recorded. */
  internal fun explicitSubmissionInstant(application: Map<String, Any?>): Instant? {
    val confirmation = application["submissionConfirmation"] as? Map<*, *>
    return listOfNotNull(
      application["submittedAt"],
      confirmation?.get("submittedAt"),
      application["submissionConfirmedAt"],
    ).firstNotNullOfOrNull(::parseInstant)
  }

  /** Parses supported timestamp values (Instant, Firestore/Proto Timestamp, Date, ISO String) into [Instant]. */
  internal fun parseInstant(value: Any?): Instant? = when (value) {
    is Instant -> value
    is FirestoreTimestamp -> value.toDate().toInstant()
    is ProtoTimestamp -> Instant.ofEpochSecond(value.seconds, value.nanos.toLong())
    is Date -> value.toInstant()
    is String -> parseInstantString(value)
    else -> null
  }

  private fun evaluateRollingWindow(
    rule: ApplicationLimitRule,
    submissionInstants: List<Instant>,
    now: Instant,
    enforcement: PolicyEnforcement,
    quotas: MutableList<QuotaEvaluation>,
    activeRules: MutableList<ActiveRule>,
  ) {
    val maxApplications = rule.validMaxApplications() ?: return
    if (!rule.hasPositiveWindow()) {
      return
    }

    val cutoff = now.atZone(ZoneOffset.UTC)
      .minusMonths(rule.windowMonths.toLong().coerceAtLeast(0))
      .minusDays(rule.windowDays.toLong().coerceAtLeast(0))
      .toInstant()
    val inWindow = submissionInstants.filter { it.isAfter(cutoff) }.sortedDescending()
    val usedSlots = inWindow.size
    val remainingSlots = (maxApplications - usedSlots).coerceAtLeast(0)
    quotas.add(QuotaEvaluation(usedSlots, maxApplications, remainingSlots, rule.priority))

    if (usedSlots >= maxApplications) {
      val eligibleAt = inWindow[maxApplications - 1]
        .atZone(ZoneOffset.UTC)
        .plusMonths(rule.windowMonths.toLong().coerceAtLeast(0))
        .plusDays(rule.windowDays.toLong().coerceAtLeast(0))
        .toInstant()
      activeRules.add(activeRule(rule, eligibleAt, enforcement))
    }
  }

  private fun evaluateRejectionCooldown(
    rule: ApplicationLimitRule,
    applications: List<Map<String, Any?>>,
    now: Instant,
    enforcement: PolicyEnforcement,
    activeRules: MutableList<ActiveRule>,
  ) {
    if (!rule.hasPositiveWindow()) {
      return
    }
    val rejections = applications.filter { application ->
      (application["status"] as? String)?.equals("REJECTED", ignoreCase = true) == true &&
        (rule.trigger != ApplicationLimitTrigger.INTERVIEW_REJECTION || isInterviewRejection(application))
    }
    val latestRejection = rejections.mapNotNull(::rejectionInstant).maxOrNull() ?: return
    val eligibleAt = latestRejection.atZone(ZoneOffset.UTC)
      .plusMonths(rule.windowMonths.toLong().coerceAtLeast(0))
      .plusDays(rule.windowDays.toLong().coerceAtLeast(0))
      .toInstant()
    if (eligibleAt.isAfter(now)) {
      activeRules.add(activeRule(rule, eligibleAt, enforcement))
    }
  }

  private fun evaluateConcurrentActive(
    rule: ApplicationLimitRule,
    applications: List<Map<String, Any?>>,
    enforcement: PolicyEnforcement,
    quotas: MutableList<QuotaEvaluation>,
    activeRules: MutableList<ActiveRule>,
  ) {
    val maxApplications = rule.validMaxApplications() ?: return
    val activeCount = applications.count { it["isOpen"] == true }
    val remainingSlots = (maxApplications - activeCount).coerceAtLeast(0)
    quotas.add(QuotaEvaluation(activeCount, maxApplications, remainingSlots, rule.priority))
    if (activeCount >= maxApplications) {
      activeRules.add(activeRule(rule, eligibleAt = null, enforcement = enforcement, isConcurrent = true))
    }
  }

  private fun evaluateCalendarPeriod(
    rule: ApplicationLimitRule,
    submissionInstants: List<Instant>,
    now: Instant,
    enforcement: PolicyEnforcement,
    quotas: MutableList<QuotaEvaluation>,
    activeRules: MutableList<ActiveRule>,
  ) {
    val maxApplications = rule.validMaxApplications() ?: return
    val (periodStart, periodEnd) = calendarPeriod(now.atZone(ZoneOffset.UTC), rule)
    val usedSlots = submissionInstants.count { instant ->
      !instant.isBefore(periodStart.toInstant()) && instant.isBefore(periodEnd.toInstant())
    }
    val remainingSlots = (maxApplications - usedSlots).coerceAtLeast(0)
    quotas.add(QuotaEvaluation(usedSlots, maxApplications, remainingSlots, rule.priority))
    if (usedSlots >= maxApplications) {
      activeRules.add(activeRule(rule, periodEnd.toInstant(), enforcement))
    }
  }

  private fun calendarPeriod(now: ZonedDateTime, rule: ApplicationLimitRule): Pair<ZonedDateTime, ZonedDateTime> {
    val startOfYear = now.withDayOfYear(1).toLocalDate().atStartOfDay(ZoneOffset.UTC)
    if (!rule.hasPositiveWindow()) {
      return startOfYear to startOfYear.plusYears(1)
    }

    var periodStart = startOfYear
    var periodEnd = periodStart
      .plusMonths(rule.windowMonths.toLong().coerceAtLeast(0))
      .plusDays(rule.windowDays.toLong().coerceAtLeast(0))
    while (!now.isBefore(periodEnd)) {
      periodStart = periodEnd
      periodEnd = periodStart
        .plusMonths(rule.windowMonths.toLong().coerceAtLeast(0))
        .plusDays(rule.windowDays.toLong().coerceAtLeast(0))
    }
    return periodStart to periodEnd
  }

  private fun activeRule(
    rule: ApplicationLimitRule,
    eligibleAt: Instant?,
    enforcement: PolicyEnforcement,
    isConcurrent: Boolean = false,
  ): ActiveRule {
    val isHardBlock = rule.scope == ApplicationLimitScope.COMPANY_WIDE && enforcement == PolicyEnforcement.HARD
    return ActiveRule(rule, eligibleAt, isConcurrent, isHardBlock)
  }

  private fun isInterviewRejection(application: Map<String, Any?>): Boolean {
    val hasInterviewLabel = sequenceOf("rejectionType", "rejectionStage", "rejectedAtStage")
      .mapNotNull { application[it] as? String }
      .any { it.contains("INTERVIEW", ignoreCase = true) }
    if (hasInterviewLabel || application["rejectedAfterInterview"] == true) {
      return true
    }
    if ((application["interviewRounds"] as? List<*>)?.isNotEmpty() == true) {
      return true
    }
    if ((application["currentInterviewRound"] as? Map<*, *>)?.isNotEmpty() == true) {
      return true
    }

    val events = ((application["events"] as? List<*>) ?: (application["timeline"] as? List<*>)).orEmpty() +
      listOfNotNull(application["terminalEvent"] as? Map<*, *>)
    return events.filterIsInstance<Map<*, *>>().any { event ->
      sequenceOf("statusFrom", "fromStatus", "statusTo", "toStatus", "status")
        .mapNotNull { event[it] as? String }
        .any { it.uppercase(Locale.ROOT) in interviewStatuses }
    }
  }

  private fun rejectionInstant(application: Map<String, Any?>): Instant? {
    val terminalEvent = application["terminalEvent"] as? Map<*, *>
    val terminalTimestamp = terminalEvent?.let(::eventInstant)
    val rejectionEventTimestamps = (
      (application["events"] as? List<*>)
        ?: (application["timeline"] as? List<*>)
      )
      .orEmpty()
      .filterIsInstance<Map<*, *>>()
      .filter { event ->
        sequenceOf("statusTo", "toStatus", "status")
          .mapNotNull { event[it] as? String }
          .any { it.equals("REJECTED", ignoreCase = true) }
      }
      .mapNotNull(::eventInstant)

    return terminalTimestamp
      ?: rejectionEventTimestamps.maxOrNull()
      ?: parseInstant(application["updatedAt"])
      ?: parseInstant(application["date"])
  }

  private fun eventInstant(event: Map<*, *>): Instant? = sequenceOf("ts", "date", "createdAt", "updatedAt")
    .mapNotNull { event[it] }
    .firstNotNullOfOrNull(::parseInstant)

  private fun hasSubmissionEvidence(application: Map<String, Any?>): Boolean =
    explicitSubmissionInstant(application) != null || application["submissionConfirmation"] is Map<*, *>

  private fun ApplicationLimitRule.validMaxApplications(): Int? = if (hasMaxApplications() && maxApplications > 0) {
    maxApplications
  } else {
    null
  }

  private fun ApplicationLimitRule.hasPositiveWindow(): Boolean = windowMonths > 0 || windowDays > 0

  private fun parseInstantString(value: String): Instant? {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) {
      return null
    }
    return runCatching { Instant.parse(trimmed) }.getOrNull()
      ?: runCatching { ZonedDateTime.parse(trimmed).toInstant() }.getOrNull()
      ?: runCatching { LocalDate.parse(trimmed).atStartOfDay(ZoneOffset.UTC).toInstant() }.getOrNull()
  }

  private fun Instant.toProtoTimestamp(): ProtoTimestamp = ProtoTimestamp.newBuilder()
    .setSeconds(epochSecond)
    .setNanos(nano)
    .build()

  /** Evaluated company policy rule currently restricting or warning on new applications. */
  private data class ActiveRule(
    /** Policy limit rule currently restricting or warning on new applications. */
    internal val rule: ApplicationLimitRule,
    /** Earliest instant at which the restriction expires, or `null` for concurrent/custom rules. */
    internal val eligibleAt: Instant?,
    /** Whether the active restriction stems from a concurrent active-application cap. */
    internal val isConcurrent: Boolean,
    /** Whether the rule enforces a hard company-wide block rather than a soft warning. */
    internal val isHardBlock: Boolean,
  )

  /** Computed quota consumption and remaining capacity for an application limit rule. */
  private data class QuotaEvaluation(
    /** Number of application slots already consumed within the rule window. */
    internal val usedSlots: Int,
    /** Maximum number of applications allowed by the rule. */
    internal val maxSlots: Int,
    /** Remaining available application slots (`maxSlots - usedSlots`, clamped at 0). */
    internal val remainingSlots: Int,
    /** Priority of the rule used to break ties when selecting the tightest quota. */
    internal val priority: Int,
  )
}
