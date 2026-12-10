package dev.fnc314.aijobtracker.records.parser

import dev.fnc314.aijobtracker.records.ApplicationLimitKind
import dev.fnc314.aijobtracker.records.ApplicationLimitScope
import dev.fnc314.aijobtracker.records.ApplicationLimitTrigger
import dev.fnc314.aijobtracker.records.PolicyEnforcement
import kotlin.test.Test
import kotlin.test.assertEquals

class ApplicationPolicyParserTest {
  @Test
  fun `round trips application policy with rules and priority`() {
    val input = mapOf(
      "enforcement" to "SOFT",
      "rawPolicyText" to "Apply to at most 3 roles within 12 months",
      "sourceUrl" to "https://salesforce.wd12.myworkdayjobs.com",
      "verifiedAt" to "2026-12-09T17:00:00Z",
      "notes" to "Workday FAQ",
      "rules" to listOf(
        mapOf(
          "kind" to "ROLLING_WINDOW",
          "maxApplications" to 3,
          "windowMonths" to 12,
          "scope" to "COMPANY_WIDE",
          "trigger" to "SUBMISSION",
          "description" to "3 apps per 12 months",
          "priority" to 1,
        ),
      ),
    )

    val proto = ApplicationPolicyParser.fromMap(input)
    assertEquals(PolicyEnforcement.SOFT, proto.enforcement)
    assertEquals(1, proto.rulesCount)
    val rule = proto.getRules(0)
    assertEquals(ApplicationLimitKind.ROLLING_WINDOW, rule.kind)
    assertEquals(3, rule.maxApplications)
    assertEquals(12, rule.windowMonths)
    assertEquals(ApplicationLimitScope.COMPANY_WIDE, rule.scope)
    assertEquals(ApplicationLimitTrigger.SUBMISSION, rule.trigger)
    assertEquals(1, rule.priority)

    val output = ApplicationPolicyParser.toMap(proto)
    assertEquals("SOFT", output["enforcement"])
    assertEquals("Apply to at most 3 roles within 12 months", output["rawPolicyText"])
    val rules = output["rules"] as List<*>
    assertEquals(1, rules.size)
    val ruleOut = rules[0] as Map<*, *>
    assertEquals("ROLLING_WINDOW", ruleOut["kind"])
    assertEquals(1, ruleOut["priority"])
  }
}
