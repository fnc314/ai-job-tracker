package dev.fnc314.aijobtracker.frontend.cli.commands

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.core.subcommands
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.int
import com.github.ajalt.mordant.rendering.TextColors.cyan
import com.github.ajalt.mordant.rendering.TextColors.gray
import com.github.ajalt.mordant.rendering.TextColors.green
import com.github.ajalt.mordant.rendering.TextColors.red
import com.github.ajalt.mordant.rendering.TextColors.yellow
import com.github.ajalt.mordant.table.table
import com.github.ajalt.mordant.terminal.Terminal
import com.google.cloud.Timestamp
import com.google.cloud.firestore.SetOptions
import dev.fnc314.aijobtracker.backend.BackendService
import dev.fnc314.aijobtracker.frontend.cli.db.RemoteDataSourceProvider
import dev.fnc314.aijobtracker.records.ApplicationLimitKind
import dev.fnc314.aijobtracker.records.ApplicationLimitScope
import dev.fnc314.aijobtracker.records.ApplicationLimitTrigger
import dev.fnc314.aijobtracker.records.ApplicationPolicy
import dev.fnc314.aijobtracker.records.PolicyEnforcement
import dev.fnc314.aijobtracker.records.parser.ApplicationPolicyParser
import dev.fnc314.aijobtracker.records.parser.CompanyMetricsParser
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant

private const val POLICY_TERMINAL_WIDTH = 200
private const val DEFAULT_RULE_PRIORITY = 1

/**
 * Top-level Clikt command for managing employer company records (`companies policy ...`).
 */
public class CompaniesCommand : CliktCommand(name = "companies") {
  init {
    subcommands(CompanyPolicyCommand())
  }

  override fun run(): Unit = Unit
}

/**
 * Clikt command group for inspecting and authoring employer application limit policies (`policy get`, `policy set`).
 */
public class CompanyPolicyCommand : CliktCommand(name = "policy") {
  init {
    subcommands(
      GetCompanyPolicyCommand(),
      SetCompanyPolicyCommand(),
    )
  }

  override fun run(): Unit = Unit
}

/**
 * Reads `applicationPolicy` and derived `metrics.applicationEligibility` for `companies/{companyId}`.
 */
internal class GetCompanyPolicyCommand : CliktCommand(name = "get") {
  private val companyId: String by argument("companyId", help = "Canonical company slug ID (e.g. salesforce)")
  private val jsonOutput: Boolean by option("--json", help = "Output as JSON").flag(default = false)

  override fun run() {
    val t = Terminal(nonInteractiveWidth = POLICY_TERMINAL_WIDTH)
    val docSnap = RemoteDataSourceProvider.remote
      .collection("companies")
      .document(companyId)
      .get()
      .get()

    if (!docSnap.exists()) {
      if (jsonOutput) {
        val emptyPayload = mapOf<String, Any?>(
          "companyId" to companyId,
          "exists" to false,
          "applicationPolicy" to null,
          "applicationEligibility" to null,
        )
        t.println(Json.encodeToString(toJsonElement(emptyPayload)))
      } else {
        t.println(yellow("Company not found: $companyId"))
      }
      return
    }

    val data = docSnap.data ?: emptyMap<String, Any?>()
    val policyMap = extractPolicyMap(data)
    val eligibilityMap = extractEligibilityMap(data)
    if (jsonOutput) {
      val payload = mapOf<String, Any?>(
        "companyId" to companyId,
        "exists" to true,
        "name" to (data["name"] ?: companyId),
        "applicationPolicy" to policyMap,
        "applicationEligibility" to eligibilityMap,
      )
      t.println(Json.encodeToString(toJsonElement(payload)))
      return
    }

    renderHumanOutput(data, policyMap, eligibilityMap, t)
  }

  private fun toStringAnyMap(raw: Any?): Map<String, Any>? = (raw as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
    (k as? String)?.let { key -> v?.let { key to it } }
  }?.toMap()

  private fun toStringNullableMap(raw: Any?): Map<String, Any?>? = (raw as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
    (k as? String)?.let { key -> key to v }
  }?.toMap()

  private fun extractPolicyMap(data: Map<String, Any?>): Map<String, Any>? {
    val rawPolicy = toStringNullableMap(data["applicationPolicy"]) ?: return null
    val parsed = ApplicationPolicyParser.fromMap(rawPolicy)
    return ApplicationPolicyParser.toMap(parsed)
  }

  private fun extractEligibilityMap(data: Map<String, Any?>): Map<String, Any?>? {
    val metricsMap = toStringNullableMap(data["metrics"]) ?: return null
    val parsedMetrics = CompanyMetricsParser.fromMap(metricsMap)
    val serializedMetrics = CompanyMetricsParser.toMap(parsedMetrics)
    return toStringNullableMap(serializedMetrics["applicationEligibility"])
      ?: toStringNullableMap(metricsMap["applicationEligibility"])
  }

  private fun renderHumanOutput(
    data: Map<String, Any?>,
    policyMap: Map<String, Any>?,
    eligibilityMap: Map<String, Any?>?,
    t: Terminal,
  ) {
    val companyName = data["name"]?.toString() ?: companyId
    t.println(cyan("=== Company Policy: $companyId ($companyName) ==="))
    renderPolicySection(policyMap, t)
    renderEligibilitySection(eligibilityMap, t)
  }

  private fun renderPolicySection(policyMap: Map<String, Any>?, t: Terminal) {
    t.println("\n" + cyan("--- Application Policy ---"))
    if (policyMap == null || policyMap.isEmpty()) {
      t.println(gray("No applicationPolicy configured."))
      return
    }
    t.println("Enforcement:  ${policyMap["enforcement"] ?: "UNSPECIFIED"}")
    t.println("Raw Policy:   ${policyMap["rawPolicyText"] ?: "-"}")
    t.println("Source URL:   ${policyMap["sourceUrl"] ?: "-"}")
    t.println("Verified At:  ${policyMap["verifiedAt"] ?: "-"}")
    t.println("Notes:        ${policyMap["notes"] ?: "-"}")

    val rules = (policyMap["rules"] as? List<*>)?.filterIsInstance<Map<*, *>>().orEmpty()
    if (rules.isEmpty()) {
      t.println(gray("No structured rules defined."))
      return
    }
    renderRuleTable(rules, t)
  }

  private fun renderRuleTable(rules: List<Map<*, *>>, t: Terminal) {
    t.println(
      table {
        header {
          row(
            cyan("Priority"),
            cyan("Kind"),
            cyan("Max"),
            cyan("Months"),
            cyan("Days"),
            cyan("Scope"),
            cyan("Trigger"),
            cyan("Description"),
          )
        }
        body {
          rules.forEach { rule ->
            row(
              (rule["priority"] ?: "-").toString(),
              (rule["kind"] ?: "-").toString(),
              (rule["maxApplications"] ?: "-").toString(),
              (rule["windowMonths"] ?: "-").toString(),
              (rule["windowDays"] ?: "-").toString(),
              (rule["scope"] ?: "-").toString(),
              (rule["trigger"] ?: "-").toString(),
              (rule["description"] ?: "-").toString(),
            )
          }
        }
      },
    )
  }

  private fun renderEligibilitySection(eligibilityMap: Map<String, Any?>?, t: Terminal) {
    t.println("\n" + cyan("--- Application Eligibility ---"))
    if (eligibilityMap == null || eligibilityMap.isEmpty()) {
      t.println(gray("No metrics.applicationEligibility computed yet."))
      return
    }
    t.println("Status:               ${eligibilityMap["status"] ?: "UNKNOWN"}")
    t.println("Is Eligible Now:      ${eligibilityMap["isEligibleNow"] ?: true}")
    t.println("Soonest Eligible At:  ${eligibilityMap["soonestEligibleAt"] ?: "-"}")
    t.println(
      "Slots (used/max/rem): ${eligibilityMap["usedSlots"] ?: "-"} / " +
        "${eligibilityMap["maxSlots"] ?: "-"} / ${eligibilityMap["remainingSlots"] ?: "-"}",
    )
    t.println("Blocking Summary:     ${eligibilityMap["blockingRuleSummary"] ?: "-"}")
    t.println("Verified Submissions: ${eligibilityMap["verifiedSubmissionCount"] ?: 0}")
    val unverified = eligibilityMap["unverifiedSubmissionIds"] as? List<*>
    if (!unverified.isNullOrEmpty()) {
      t.println(yellow("Unverified IDs:       ${unverified.joinToString(", ")}"))
    }
    val mismatches = eligibilityMap["timestampMismatchIds"] as? List<*>
    if (!mismatches.isNullOrEmpty()) {
      t.println(yellow("Timestamp Mismatches: ${mismatches.joinToString(", ")}"))
    }
    t.println("Evaluated At:         ${eligibilityMap["evaluatedAt"] ?: "-"}")
  }
}

/**
 * Writes `applicationPolicy` onto `companies/{companyId}` using [ApplicationPolicyParser] and triggers
 * `BackendService.recalculateCompanyMetrics(companyId)`.
 */
internal class SetCompanyPolicyCommand : CliktCommand(name = "set") {
  private val companyId: String by argument("companyId", help = "Canonical company slug ID (e.g. salesforce)")
  private val kind: String? by option(
    "--kind",
    help = "Rule kind (ROLLING_WINDOW, REJECTION_COOLDOWN, CONCURRENT_ACTIVE, CALENDAR_PERIOD, CUSTOM)",
  )
  private val maxApplications: Int? by option("--max", help = "Maximum applications allowed").int()
  private val windowMonths: Int? by option("--months", help = "Window length in months").int()
  private val windowDays: Int? by option("--days", help = "Window length in days").int()
  private val scope: String? by option(
    "--scope",
    help = "Rule scope (COMPANY_WIDE, SAME_ROLE_FAMILY, SAME_TEAM, SAME_REQUISITION)",
  )
  private val trigger: String? by option(
    "--trigger",
    help = "Rule trigger (SUBMISSION, ANY_REJECTION, INTERVIEW_REJECTION)",
  )
  private val enforcement: String? by option(
    "--enforcement",
    help = "Policy enforcement (HARD, SOFT, ADVISORY, UNKNOWN)",
  )
  private val priority: Int? by option("--priority", help = "Ascending rule priority (default: 1)").int()
  private val rawText: String? by option("--raw", help = "Verbatim policy text from employer career site or FAQ")
  private val description: String? by option("--description", help = "Human-readable rule description")
  private val sourceUrl: String? by option("--source-url", help = "Source URL for the policy")
  private val notes: String? by option("--notes", help = "Additional operator notes")
  private val appendRule: Boolean by option(
    "--append",
    help = "Append this rule to existing rules instead of replacing",
  ).flag(default = false)
  private val dryRun: Boolean by option(
    "--dry-run",
    help = "Preview parsed policy without writing or recalculating",
  ).flag(default = false)
  private val jsonOutput: Boolean by option("--json", help = "Output as JSON").flag(default = false)

  override fun run() {
    val t = Terminal(nonInteractiveWidth = POLICY_TERMINAL_WIDTH)
    if (!dryRun) {
      RemoteDataSourceProvider.assertWritesAllowed("company policy update")
    }

    val db = RemoteDataSourceProvider.remote
    val docRef = db.collection("companies").document(companyId)
    val existingSnap = docRef.get().get()

    val existingPolicyMap = (existingSnap.data?.get("applicationPolicy") as? Map<*, *>)
      ?.entries
      ?.mapNotNull { (k, v) -> (k as? String)?.let { it to v } }
      ?.toMap()

    val request = CompanyPolicyUpdateRequest(
      kind = kind,
      maxApplications = maxApplications,
      windowMonths = windowMonths,
      windowDays = windowDays,
      scope = scope,
      trigger = trigger,
      enforcement = enforcement,
      priority = priority,
      rawPolicyText = rawText,
      description = description,
      sourceUrl = sourceUrl,
      notes = notes,
      appendRule = appendRule,
    )

    val policyProto = try {
      CompanyPolicyInputBuilder.buildPolicy(request, existingPolicyMap)
    } catch (e: IllegalArgumentException) {
      t.println(red("Error: ${e.message}"))
      throw ProgramResult(1)
    }

    val policyMap = ApplicationPolicyParser.toMap(policyProto)
    if (dryRun) {
      renderResult(policyMap, recalcResult = null, t = t)
      return
    }

    val docUpdate = mutableMapOf<String, Any>(
      "companyId" to companyId,
      "applicationPolicy" to policyMap,
      "updatedAt" to Timestamp.now(),
    )
    if (!existingSnap.exists()) {
      docUpdate["name"] = companyId
    }
    docRef.set(docUpdate, SetOptions.merge()).get()

    val recalcResult = BackendService.recalculateCompanyMetrics(companyId)
    renderResult(policyMap, recalcResult, t)
  }

  private fun renderResult(
    policyMap: Map<String, Any>,
    recalcResult: Map<String, Any>?,
    t: Terminal,
  ) {
    if (jsonOutput) {
      val payload = mapOf<String, Any?>(
        "companyId" to companyId,
        "dryRun" to dryRun,
        "applicationPolicy" to policyMap,
        "recalculate" to recalcResult,
      )
      t.println(Json.encodeToString(toJsonElement(payload)))
      return
    }

    if (dryRun) {
      t.println(yellow("[DRY RUN] Parsed applicationPolicy for $companyId (not written):"))
    } else {
      t.println(green("✓ Updated applicationPolicy for companies/$companyId"))
    }
    t.println("  Policy: $policyMap")
    if (recalcResult != null) {
      t.println(green("✓ Recalculated company metrics: $recalcResult"))
    }
  }
}

/**
 * Input options captured by `tracker companies policy set` before parsing into [ApplicationPolicy].
 */
internal data class CompanyPolicyUpdateRequest(
  /** Limit rule kind enum token (for example `ROLLING_WINDOW` or `REJECTION_COOLDOWN`). */
  internal val kind: String? = null,
  /** Maximum applications permitted within the rule window. */
  internal val maxApplications: Int? = null,
  /** Cooldown or rolling window duration in months. */
  internal val windowMonths: Int? = null,
  /** Cooldown or rolling window duration in days. */
  internal val windowDays: Int? = null,
  /** Rule scope enum token (for example `COMPANY_WIDE`). */
  internal val scope: String? = null,
  /** Rule trigger enum token (for example `SUBMISSION` or `ANY_REJECTION`). */
  internal val trigger: String? = null,
  /** Policy enforcement severity enum token (for example `HARD` or `SOFT`). */
  internal val enforcement: String? = null,
  /** Ascending rule evaluation priority. */
  internal val priority: Int? = null,
  /** Verbatim policy text from employer documentation. */
  internal val rawPolicyText: String? = null,
  /** Human-readable summary of the rule. */
  internal val description: String? = null,
  /** Source URL documenting the employer policy. */
  internal val sourceUrl: String? = null,
  /** Optional operator notes about the policy. */
  internal val notes: String? = null,
  /** Whether to append the new rule to existing rules rather than replacing them. */
  internal val appendRule: Boolean = false,
)

/**
 * Validates CLI policy arguments and constructs a canonical [ApplicationPolicy] via [ApplicationPolicyParser].
 */
internal object CompanyPolicyInputBuilder {
  /**
   * Builds an [ApplicationPolicy] proto from [request], optionally merging or appending onto [existingPolicyMap].
   *
   * @throws IllegalArgumentException if arguments are missing, conflicting, or contain invalid enum names.
   */
  internal fun buildPolicy(
    request: CompanyPolicyUpdateRequest,
    existingPolicyMap: Map<String, Any?>? = null,
    verifiedAtIso: String = Instant.now().toString(),
  ): ApplicationPolicy {
    val existing = existingPolicyMap?.let(ApplicationPolicyParser::fromMap)
    val hasRuleInputs = hasRuleArguments(request)
    val hasMetadataInputs = hasMetadataArguments(request)

    require(hasRuleInputs || hasMetadataInputs) {
      "Specify at least one rule flag (--kind, --max, --months, --days) or metadata flag (--enforcement, --raw, --source-url, --notes)."
    }

    val mergedMap = mutableMapOf<String, Any?>()
    val rulesList = buildRulesList(request, existing, hasRuleInputs)
    if (rulesList.isNotEmpty()) {
      mergedMap["rules"] = rulesList
    }

    val resolvedEnforcement = resolveEnforcement(request.enforcement, existing)
    if (resolvedEnforcement != PolicyEnforcement.POLICY_ENFORCEMENT_UNSPECIFIED) {
      mergedMap["enforcement"] = if (resolvedEnforcement == PolicyEnforcement.POLICY_ENFORCEMENT_UNKNOWN) {
        "UNKNOWN"
      } else {
        resolvedEnforcement.name
      }
    }

    val rawPolicy = request.rawPolicyText ?: existing?.rawPolicyText?.takeIf { it.isNotBlank() }
    rawPolicy?.let { mergedMap["rawPolicyText"] = it }

    val sourceUrl = request.sourceUrl ?: existing?.sourceUrl?.takeIf { it.isNotBlank() }
    sourceUrl?.let { mergedMap["sourceUrl"] = it }

    val notes = request.notes ?: existing?.notes?.takeIf { it.isNotBlank() }
    notes?.let { mergedMap["notes"] = it }

    mergedMap["verifiedAt"] = verifiedAtIso
    return ApplicationPolicyParser.fromMap(mergedMap)
  }

  private fun hasRuleArguments(request: CompanyPolicyUpdateRequest): Boolean = listOfNotNull(
    request.kind,
    request.maxApplications,
    request.windowMonths,
    request.windowDays,
    request.scope,
    request.trigger,
    request.description,
  ).isNotEmpty()

  private fun hasMetadataArguments(request: CompanyPolicyUpdateRequest): Boolean = listOfNotNull(
    request.enforcement,
    request.rawPolicyText,
    request.sourceUrl,
    request.notes,
  ).isNotEmpty()

  private fun buildRulesList(
    request: CompanyPolicyUpdateRequest,
    existing: ApplicationPolicy?,
    hasRuleInputs: Boolean,
  ): List<Map<String, Any>> {
    val existingRuleMaps = existing
      ?.let(ApplicationPolicyParser::toMap)
      ?.get("rules")
      ?.let { it as? List<*> }
      ?.mapNotNull { item ->
        (item as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
          (k as? String)?.let { key -> v?.let { key to it } }
        }?.toMap()
      }
      .orEmpty()

    if (!hasRuleInputs) {
      return existingRuleMaps
    }

    val kindEnum = parseKind(request.kind)
    val scopeEnum = parseScope(request.scope)
    val triggerEnum = parseTrigger(request.trigger, kindEnum)
    val newRule = buildRuleMap(request, kindEnum, scopeEnum, triggerEnum)

    return if (request.appendRule) {
      existingRuleMaps + newRule
    } else {
      listOf(newRule)
    }
  }

  private fun buildRuleMap(
    request: CompanyPolicyUpdateRequest,
    kindEnum: ApplicationLimitKind,
    scopeEnum: ApplicationLimitScope,
    triggerEnum: ApplicationLimitTrigger,
  ): Map<String, Any> {
    val map = mutableMapOf<String, Any>(
      "kind" to kindEnum.name,
      "scope" to scopeEnum.name,
      "trigger" to triggerEnum.name,
      "priority" to (request.priority ?: DEFAULT_RULE_PRIORITY),
    )
    request.maxApplications?.let {
      require(it >= 0) { "--max must be non-negative (got $it)." }
      map["maxApplications"] = it
    }
    request.windowMonths?.let {
      require(it >= 0) { "--months must be non-negative (got $it)." }
      map["windowMonths"] = it
    }
    request.windowDays?.let {
      require(it >= 0) { "--days must be non-negative (got $it)." }
      map["windowDays"] = it
    }
    request.description?.takeIf { it.isNotBlank() }?.let {
      map["description"] = it
    }
    return map
  }

  private fun parseKind(raw: String?): ApplicationLimitKind {
    val token = requireNotNull(raw?.takeIf { it.isNotBlank() }) {
      "--kind is required when defining a limit rule " +
        "(ROLLING_WINDOW, REJECTION_COOLDOWN, CONCURRENT_ACTIVE, CALENDAR_PERIOD, CUSTOM)."
    }
    val normalized = normalizeEnumToken(token)
    val parsed = runCatching { ApplicationLimitKind.valueOf(normalized) }.getOrNull()
    require(
      parsed != null &&
        parsed != ApplicationLimitKind.APPLICATION_LIMIT_KIND_UNSPECIFIED &&
        parsed != ApplicationLimitKind.UNRECOGNIZED,
    ) {
      "Invalid --kind '$raw'. Expected one of: " +
        "ROLLING_WINDOW, REJECTION_COOLDOWN, CONCURRENT_ACTIVE, CALENDAR_PERIOD, CUSTOM."
    }
    return parsed
  }

  private fun parseScope(raw: String?): ApplicationLimitScope {
    if (raw.isNullOrBlank()) {
      return ApplicationLimitScope.COMPANY_WIDE
    }
    val normalized = normalizeEnumToken(raw)
    val parsed = runCatching { ApplicationLimitScope.valueOf(normalized) }.getOrNull()
    require(
      parsed != null &&
        parsed != ApplicationLimitScope.APPLICATION_LIMIT_SCOPE_UNSPECIFIED &&
        parsed != ApplicationLimitScope.UNRECOGNIZED,
    ) {
      "Invalid --scope '$raw'. Expected one of: " +
        "COMPANY_WIDE, SAME_ROLE_FAMILY, SAME_TEAM, SAME_REQUISITION."
    }
    return parsed
  }

  private fun parseTrigger(raw: String?, kindEnum: ApplicationLimitKind): ApplicationLimitTrigger {
    if (raw.isNullOrBlank()) {
      return if (kindEnum == ApplicationLimitKind.REJECTION_COOLDOWN) {
        ApplicationLimitTrigger.ANY_REJECTION
      } else {
        ApplicationLimitTrigger.SUBMISSION
      }
    }
    val normalized = normalizeEnumToken(raw)
    val parsed = runCatching { ApplicationLimitTrigger.valueOf(normalized) }.getOrNull()
    require(
      parsed != null &&
        parsed != ApplicationLimitTrigger.APPLICATION_LIMIT_TRIGGER_UNSPECIFIED &&
        parsed != ApplicationLimitTrigger.UNRECOGNIZED,
    ) {
      "Invalid --trigger '$raw'. Expected one of: SUBMISSION, ANY_REJECTION, INTERVIEW_REJECTION."
    }
    return parsed
  }

  private fun resolveEnforcement(raw: String?, existing: ApplicationPolicy?): PolicyEnforcement {
    if (raw.isNullOrBlank()) {
      return existing?.enforcement ?: PolicyEnforcement.POLICY_ENFORCEMENT_UNKNOWN
    }
    val normalized = normalizeEnumToken(raw)
    val resolved = when (normalized) {
      "UNKNOWN", "POLICY_ENFORCEMENT_UNKNOWN" -> PolicyEnforcement.POLICY_ENFORCEMENT_UNKNOWN
      else -> runCatching { PolicyEnforcement.valueOf(normalized) }.getOrNull()
    }
    require(
      resolved != null &&
        resolved != PolicyEnforcement.POLICY_ENFORCEMENT_UNSPECIFIED &&
        resolved != PolicyEnforcement.UNRECOGNIZED,
    ) {
      "Invalid --enforcement '$raw'. Expected one of: HARD, SOFT, ADVISORY, UNKNOWN."
    }
    return resolved
  }

  private fun normalizeEnumToken(raw: String): String = raw.trim().replace('-', '_').uppercase()
}

private fun toJsonElement(value: Any?): JsonElement = when (value) {
  null -> JsonNull
  is Boolean -> JsonPrimitive(value)
  is Number -> JsonPrimitive(value)
  is String -> JsonPrimitive(value)
  is Map<*, *> -> JsonObject(value.entries.associate { (k, v) -> k.toString() to toJsonElement(v) })
  is Iterable<*> -> JsonArray(value.map(::toJsonElement))
  else -> JsonPrimitive(value.toString())
}
