package dev.fnc314.aijobtracker.backend.service

import dev.fnc314.aijobtracker.records.ApplicationLimitKind
import dev.fnc314.aijobtracker.records.ApplicationLimitRule
import dev.fnc314.aijobtracker.records.ApplicationLimitScope
import dev.fnc314.aijobtracker.records.ApplicationLimitTrigger
import dev.fnc314.aijobtracker.records.ApplicationPolicy
import dev.fnc314.aijobtracker.records.EligibilityStatus
import dev.fnc314.aijobtracker.records.PolicyEnforcement
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ApplicationEligibilityEvaluatorTest {
  private val now = Instant.parse("2025-05-15T12:00:00Z")

  @Test
  fun `given no policy when evaluating then status is unknown and eligibility remains true`() {
    val missing = ApplicationEligibilityEvaluator.evaluate(null, emptyList(), now)
    val empty = ApplicationEligibilityEvaluator.evaluate(ApplicationPolicy.getDefaultInstance(), emptyList(), now)

    assertEquals(EligibilityStatus.ELIGIBILITY_STATUS_UNKNOWN, missing.status)
    assertEquals(EligibilityStatus.ELIGIBILITY_STATUS_UNKNOWN, empty.status)
    assertTrue(missing.isEligibleNow)
    assertEquals(now, missing.evaluatedAt.toInstant())
  }

  @Test
  fun `given submitted and evidenced post submission records when counting then non submissions are excluded`() {
    val applications = listOf(
      application("SUBMITTED", "2025-05-14T12:00:00Z"),
      application("SUBMITTED", "2025-05-13T12:00:00Z"),
      application("INTERVIEWING", "2025-05-12T12:00:00Z"),
      mapOf(
        "id" to "offer",
        "status" to "OFFER",
        "submissionConfirmation" to mapOf("isConfirmed" to true, "submittedAt" to "2025-05-11T12:00:00Z"),
      ),
      mapOf("id" to "rejected", "status" to "REJECTED", "submissionConfirmedAt" to "2025-05-10T12:00:00Z"),
      application("DRAFTED", "2025-05-09T12:00:00Z"),
      application("RANKED", "2025-05-08T12:00:00Z"),
      application("LEAD", "2025-05-07T12:00:00Z"),
      application("NOT_APPLIED", "2025-05-06T12:00:00Z"),
      application("APPLIED", "2025-05-05T12:00:00Z"),
      mapOf("id" to "unsubstantiated-interview", "status" to "INTERVIEWING", "date" to "2025-05-04T12:00:00Z"),
    )
    val policy = policy(
      PolicyEnforcement.HARD,
      rule(ApplicationLimitKind.ROLLING_WINDOW, maxApplications = 10, months = 12),
    )

    val result = ApplicationEligibilityEvaluator.evaluate(policy, applications, now)

    assertEquals(5, result.usedSlots)
    assertEquals(10, result.maxSlots)
    assertEquals(5, result.remainingSlots)
    assertEquals(EligibilityStatus.ELIGIBLE, result.status)
    assertTrue(result.isEligibleNow)
  }

  @Test
  fun `given rolling limit under quota or expired window when evaluating then applications remain eligible`() {
    val policy = policy(
      PolicyEnforcement.HARD,
      rule(ApplicationLimitKind.ROLLING_WINDOW, maxApplications = 2, months = 12),
    )
    val underQuota = ApplicationEligibilityEvaluator.evaluate(
      policy,
      listOf(
        application("SUBMITTED", "2025-05-10T12:00:00Z"),
        application("DRAFTED", "2025-05-09T12:00:00Z"),
        application("LEAD", "2025-05-08T12:00:00Z"),
      ),
      now,
    )
    val expired = ApplicationEligibilityEvaluator.evaluate(
      policy,
      listOf(application("SUBMITTED", "2024-01-01T12:00:00Z")),
      now,
    )

    assertEquals(1, underQuota.usedSlots)
    assertEquals(1, underQuota.remainingSlots)
    assertEquals(EligibilityStatus.ELIGIBLE, underQuota.status)
    assertEquals(0, expired.usedSlots)
    assertTrue(expired.isEligibleNow)
    assertFalse(expired.hasSoonestEligibleAt())
  }

  @Test
  fun `given rolling limit at quota when evaluating then eligibility is blocked until oldest required slot expires`() {
    val policy = policy(
      PolicyEnforcement.HARD,
      rule(ApplicationLimitKind.ROLLING_WINDOW, maxApplications = 2, months = 12),
    )
    val result = ApplicationEligibilityEvaluator.evaluate(
      policy,
      listOf(
        application("SUBMITTED", "2025-05-14T12:00:00Z"),
        application("SUBMITTED", "2025-05-13T12:00:00Z"),
      ),
      now,
    )

    assertEquals(EligibilityStatus.COOLDOWN_ACTIVE, result.status)
    assertFalse(result.isEligibleNow)
    assertEquals(0, result.remainingSlots)
    assertEquals(Instant.parse("2026-05-13T12:00:00Z"), result.soonestEligibleAt.toInstant())
  }

  @Test
  fun `given leap day submission when rolling twelve months then eligibility date clamps to February twenty eighth`() {
    val policy = policy(
      PolicyEnforcement.HARD,
      rule(ApplicationLimitKind.ROLLING_WINDOW, maxApplications = 1, months = 12),
    )
    val result = ApplicationEligibilityEvaluator.evaluate(
      policy,
      listOf(application("SUBMITTED", "2024-02-29T09:30:00Z")),
      Instant.parse("2024-03-15T00:00:00Z"),
    )

    assertEquals(Instant.parse("2025-02-28T09:30:00Z"), result.soonestEligibleAt.toInstant())
  }

  @Test
  fun `given January month end submission when rolling one month then eligibility date clamps to February end`() {
    val policy = policy(
      PolicyEnforcement.HARD,
      rule(ApplicationLimitKind.ROLLING_WINDOW, maxApplications = 1, months = 1),
    )
    val result = ApplicationEligibilityEvaluator.evaluate(
      policy,
      listOf(application("SUBMITTED", "2026-01-31T23:00:00Z")),
      Instant.parse("2026-02-01T00:00:00Z"),
    )

    assertEquals(Instant.parse("2026-02-28T23:00:00Z"), result.soonestEligibleAt.toInstant())
  }

  @Test
  fun `given day based rolling limit at quota when evaluating then window days determine expiry`() {
    val policy = policy(
      PolicyEnforcement.HARD,
      rule(ApplicationLimitKind.ROLLING_WINDOW, maxApplications = 1, days = 30),
    )
    val result = ApplicationEligibilityEvaluator.evaluate(
      policy,
      listOf(application("SUBMITTED", "2025-05-01T12:00:00Z")),
      now,
    )

    assertEquals(Instant.parse("2025-05-31T12:00:00Z"), result.soonestEligibleAt.toInstant())
  }

  @Test
  fun `given rejection cooldown when any rejection is active and interview rejection ignores others`() {
    val rejection = mapOf(
      "id" to "rejected-app",
      "status" to "REJECTED",
      "submittedAt" to "2025-03-01T12:00:00Z",
      "updatedAt" to "2025-04-15T12:00:00Z",
    )
    val anyPolicy = policy(
      PolicyEnforcement.HARD,
      rule(
        ApplicationLimitKind.REJECTION_COOLDOWN,
        months = 3,
        trigger = ApplicationLimitTrigger.ANY_REJECTION,
      ),
    )
    val interviewPolicy = policy(
      PolicyEnforcement.HARD,
      rule(
        ApplicationLimitKind.REJECTION_COOLDOWN,
        months = 3,
        trigger = ApplicationLimitTrigger.INTERVIEW_REJECTION,
      ),
    )

    val anyResult = ApplicationEligibilityEvaluator.evaluate(anyPolicy, listOf(rejection), now)
    val interviewResult = ApplicationEligibilityEvaluator.evaluate(interviewPolicy, listOf(rejection), now)

    assertEquals(EligibilityStatus.COOLDOWN_ACTIVE, anyResult.status)
    assertEquals(Instant.parse("2025-07-15T12:00:00Z"), anyResult.soonestEligibleAt.toInstant())
    assertEquals(EligibilityStatus.ELIGIBLE, interviewResult.status)
    assertTrue(interviewResult.isEligibleNow)
  }

  @Test
  fun `given interview rejection with terminal event timestamp when cooldown applies then event time is used`() {
    val rejected = mapOf(
      "id" to "interview-rejected",
      "status" to "REJECTED",
      "submittedAt" to "2025-03-01T12:00:00Z",
      "terminalEvent" to mapOf("ts" to "2025-04-15T12:00:00Z", "statusFrom" to "INTERVIEWING"),
    )
    val policy = policy(
      PolicyEnforcement.HARD,
      rule(
        ApplicationLimitKind.REJECTION_COOLDOWN,
        months = 2,
        trigger = ApplicationLimitTrigger.INTERVIEW_REJECTION,
      ),
    )

    val result = ApplicationEligibilityEvaluator.evaluate(policy, listOf(rejected), now)

    assertEquals(Instant.parse("2025-06-15T12:00:00Z"), result.soonestEligibleAt.toInstant())
    assertEquals(EligibilityStatus.COOLDOWN_ACTIVE, result.status)
  }

  @Test
  fun `given concurrent active cap reached when evaluating then eligibility is blocked without a date`() {
    val policy = policy(
      PolicyEnforcement.HARD,
      rule(ApplicationLimitKind.CONCURRENT_ACTIVE, maxApplications = 2),
    )
    val result = ApplicationEligibilityEvaluator.evaluate(
      policy,
      listOf(
        application("SUBMITTED", "2025-05-14T12:00:00Z", isOpen = true),
        application("INTERVIEWING", "2025-05-13T12:00:00Z", isOpen = true),
        application("DRAFTED", "2025-05-12T12:00:00Z", isOpen = true),
      ),
      now,
    )

    assertEquals(EligibilityStatus.BLOCKED_CONCURRENT, result.status)
    assertFalse(result.isEligibleNow)
    assertFalse(result.hasSoonestEligibleAt())
    assertEquals(2, result.usedSlots)
  }

  @Test
  fun `given calendar period quota reached when evaluating then next period boundary is returned`() {
    val policy = policy(
      PolicyEnforcement.HARD,
      rule(ApplicationLimitKind.CALENDAR_PERIOD, maxApplications = 1, months = 12),
    )
    val result = ApplicationEligibilityEvaluator.evaluate(
      policy,
      listOf(application("SUBMITTED", "2025-02-01T12:00:00Z")),
      now,
    )

    assertEquals(EligibilityStatus.COOLDOWN_ACTIVE, result.status)
    assertEquals(Instant.parse("2026-01-01T00:00:00Z"), result.soonestEligibleAt.toInstant())
  }

  @Test
  fun `given multiple active rules when evaluating then latest date and ascending priority summary are used`() {
    val policy = policy(
      PolicyEnforcement.HARD,
      rule(
        ApplicationLimitKind.ROLLING_WINDOW,
        maxApplications = 1,
        months = 12,
        description = "rolling quota",
        priority = 20,
      ),
      rule(
        ApplicationLimitKind.REJECTION_COOLDOWN,
        months = 3,
        trigger = ApplicationLimitTrigger.ANY_REJECTION,
        description = "rejection cooldown",
        priority = 5,
      ),
    )
    val applications = listOf(
      application("SUBMITTED", "2024-08-01T12:00:00Z"),
      mapOf(
        "id" to "rejected",
        "status" to "REJECTED",
        "submittedAt" to "2024-12-01T12:00:00Z",
        "updatedAt" to "2025-04-01T12:00:00Z",
      ),
    )

    val result = ApplicationEligibilityEvaluator.evaluate(policy, applications, now)

    assertEquals(Instant.parse("2025-12-01T12:00:00Z"), result.soonestEligibleAt.toInstant())
    assertTrue(result.blockingRuleSummary.startsWith("5: rejection cooldown"))
    assertTrue(
      result.blockingRuleSummary.indexOf(
        "20: rolling quota",
      ) > result.blockingRuleSummary.indexOf("5: rejection cooldown"),
    )
    assertEquals(2, result.usedSlots)
    assertEquals(0, result.remainingSlots)
  }

  @Test
  fun `given custom limit rule when evaluating then policy is limited without hard block`() {
    val policy = policy(
      PolicyEnforcement.HARD,
      rule(ApplicationLimitKind.CUSTOM, description = "Ask recruiter before applying"),
    )

    val result = ApplicationEligibilityEvaluator.evaluate(policy, emptyList(), now)

    assertEquals(EligibilityStatus.LIMITED, result.status)
    assertTrue(result.isEligibleNow)
    assertTrue(result.blockingRuleSummary.contains("Ask recruiter before applying"))
  }

  @Test
  fun `given each enforcement and scope combination when a quota is active then only company wide hard rules block`() {
    val scopes = listOf(
      ApplicationLimitScope.COMPANY_WIDE,
      ApplicationLimitScope.SAME_ROLE_FAMILY,
      ApplicationLimitScope.SAME_TEAM,
      ApplicationLimitScope.SAME_REQUISITION,
    )
    val enforcements = listOf(
      PolicyEnforcement.HARD,
      PolicyEnforcement.SOFT,
      PolicyEnforcement.ADVISORY,
    )
    val submitted = listOf(application("SUBMITTED", "2025-05-14T12:00:00Z"))

    for (enforcement in enforcements) {
      for (scope in scopes) {
        val result = ApplicationEligibilityEvaluator.evaluate(
          policy(
            enforcement,
            rule(ApplicationLimitKind.ROLLING_WINDOW, maxApplications = 1, months = 12, scope = scope),
          ),
          submitted,
          now,
        )
        val shouldBlock = enforcement == PolicyEnforcement.HARD && scope == ApplicationLimitScope.COMPANY_WIDE

        assertEquals(!shouldBlock, result.isEligibleNow, "$enforcement + $scope")
        assertEquals(
          if (shouldBlock) {
            EligibilityStatus.COOLDOWN_ACTIVE
          } else {
            EligibilityStatus.LIMITED
          },
          result.status,
          "$enforcement + $scope",
        )
        assertTrue(result.hasSoonestEligibleAt(), "$enforcement + $scope")
      }
    }
  }

  private fun application(
    status: String,
    submittedAt: String,
    isOpen: Boolean = false,
  ): Map<String, Any?> = mapOf(
    "id" to "$status-$submittedAt",
    "status" to status,
    "submittedAt" to submittedAt,
    "isOpen" to isOpen,
  )

  private fun rule(
    kind: ApplicationLimitKind,
    maxApplications: Int? = null,
    months: Int? = null,
    days: Int? = null,
    scope: ApplicationLimitScope = ApplicationLimitScope.COMPANY_WIDE,
    trigger: ApplicationLimitTrigger = ApplicationLimitTrigger.SUBMISSION,
    description: String = "",
    priority: Int = 0,
  ): ApplicationLimitRule = ApplicationLimitRule.newBuilder()
    .setKind(kind)
    .setScope(scope)
    .setTrigger(trigger)
    .setDescription(description)
    .setPriority(priority)
    .apply {
      maxApplications?.let(::setMaxApplications)
      months?.let(::setWindowMonths)
      days?.let(::setWindowDays)
    }
    .build()

  private fun policy(enforcement: PolicyEnforcement, vararg rules: ApplicationLimitRule): ApplicationPolicy =
    ApplicationPolicy.newBuilder()
      .setEnforcement(enforcement)
      .addAllRules(rules.toList())
      .build()

  private fun com.google.protobuf.Timestamp.toInstant(): Instant = Instant.ofEpochSecond(seconds, nanos.toLong())
}
