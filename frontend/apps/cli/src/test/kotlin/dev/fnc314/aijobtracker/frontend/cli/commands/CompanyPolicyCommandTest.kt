package dev.fnc314.aijobtracker.frontend.cli.commands

import dev.fnc314.aijobtracker.records.ApplicationLimitKind
import dev.fnc314.aijobtracker.records.ApplicationLimitScope
import dev.fnc314.aijobtracker.records.ApplicationLimitTrigger
import dev.fnc314.aijobtracker.records.PolicyEnforcement
import dev.fnc314.aijobtracker.records.parser.ApplicationPolicyParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CompanyPolicyCommandTest {
  @Test
  fun `builds salesforce rolling window policy with defaults`() {
    val policy = CompanyPolicyInputBuilder.buildPolicy(
      request = CompanyPolicyUpdateRequest(
        kind = "rolling_window",
        maxApplications = 3,
        windowMonths = 12,
        enforcement = "soft",
        rawPolicyText = "Apply to at most 3 roles within 12 months",
      ),
      verifiedAtIso = "2026-12-09T17:00:00Z",
    )

    assertEquals(PolicyEnforcement.SOFT, policy.enforcement)
    assertEquals("Apply to at most 3 roles within 12 months", policy.rawPolicyText)
    assertEquals(1, policy.rulesCount)
    val rule = policy.getRules(0)
    assertEquals(ApplicationLimitKind.ROLLING_WINDOW, rule.kind)
    assertEquals(3, rule.maxApplications)
    assertEquals(12, rule.windowMonths)
    assertFalse(rule.hasWindowDays())
    assertEquals(ApplicationLimitScope.COMPANY_WIDE, rule.scope)
    assertEquals(ApplicationLimitTrigger.SUBMISSION, rule.trigger)
    assertEquals(1, rule.priority)

    val serialized = ApplicationPolicyParser.toMap(policy)
    assertEquals("SOFT", serialized["enforcement"])
    assertEquals("2026-12-09", serialized["verifiedAt"])
  }

  @Test
  fun `builds rejection cooldown rule with explicit days scope trigger and priority`() {
    val policy = CompanyPolicyInputBuilder.buildPolicy(
      request = CompanyPolicyUpdateRequest(
        kind = "rejection-cooldown",
        windowDays = 180,
        scope = "same_role_family",
        trigger = "interview_rejection",
        enforcement = "hard",
        priority = 2,
      ),
      verifiedAtIso = "2026-12-09T17:00:00Z",
    )

    assertEquals(PolicyEnforcement.HARD, policy.enforcement)
    val rule = policy.getRules(0)
    assertEquals(ApplicationLimitKind.REJECTION_COOLDOWN, rule.kind)
    assertEquals(180, rule.windowDays)
    assertEquals(ApplicationLimitScope.SAME_ROLE_FAMILY, rule.scope)
    assertEquals(ApplicationLimitTrigger.INTERVIEW_REJECTION, rule.trigger)
    assertEquals(2, rule.priority)
  }

  @Test
  fun `defaults rejection cooldown trigger to ANY_REJECTION and maps UNKNOWN enforcement`() {
    val policy = CompanyPolicyInputBuilder.buildPolicy(
      request = CompanyPolicyUpdateRequest(
        kind = "REJECTION_COOLDOWN",
        windowMonths = 6,
        enforcement = "unknown",
      ),
      verifiedAtIso = "2026-12-09T17:00:00Z",
    )

    assertEquals(PolicyEnforcement.POLICY_ENFORCEMENT_UNKNOWN, policy.enforcement)
    assertEquals(ApplicationLimitTrigger.ANY_REJECTION, policy.getRules(0).trigger)
  }

  @Test
  fun `appends rule onto existing policy without dropping metadata`() {
    val existing = mapOf(
      "enforcement" to "HARD",
      "rawPolicyText" to "Max 3 per year and 1 active",
      "sourceUrl" to "https://example.com/careers",
      "rules" to listOf(
        mapOf(
          "kind" to "ROLLING_WINDOW",
          "maxApplications" to 3,
          "windowMonths" to 12,
          "scope" to "COMPANY_WIDE",
          "trigger" to "SUBMISSION",
          "priority" to 1,
        ),
      ),
    )

    val updated = CompanyPolicyInputBuilder.buildPolicy(
      request = CompanyPolicyUpdateRequest(
        kind = "concurrent_active",
        maxApplications = 1,
        priority = 2,
        appendRule = true,
      ),
      existingPolicyMap = existing,
      verifiedAtIso = "2026-12-09T18:00:00Z",
    )

    assertEquals(PolicyEnforcement.HARD, updated.enforcement)
    assertEquals("Max 3 per year and 1 active", updated.rawPolicyText)
    assertEquals("https://example.com/careers", updated.sourceUrl)
    assertEquals(2, updated.rulesCount)
    assertEquals(ApplicationLimitKind.ROLLING_WINDOW, updated.getRules(0).kind)
    assertEquals(ApplicationLimitKind.CONCURRENT_ACTIVE, updated.getRules(1).kind)
    assertEquals(2, updated.getRules(1).priority)
  }

  @Test
  fun `rejects rule parameters without kind or invalid enum values`() {
    val missingKind = assertFailsWith<IllegalArgumentException> {
      CompanyPolicyInputBuilder.buildPolicy(
        request = CompanyPolicyUpdateRequest(maxApplications = 3),
      )
    }
    assertTrue(missingKind.message.orEmpty().contains("--kind"))

    val badKind = assertFailsWith<IllegalArgumentException> {
      CompanyPolicyInputBuilder.buildPolicy(
        request = CompanyPolicyUpdateRequest(kind = "not_a_kind"),
      )
    }
    assertTrue(badKind.message.orEmpty().contains("Invalid --kind"))

    val emptyReq = assertFailsWith<IllegalArgumentException> {
      CompanyPolicyInputBuilder.buildPolicy(request = CompanyPolicyUpdateRequest())
    }
    assertTrue(emptyReq.message.orEmpty().contains("Specify at least one"))
  }
}
