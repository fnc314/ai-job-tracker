package dev.fnc314.aijobtracker.records.parser

import com.google.protobuf.Timestamp
import dev.fnc314.aijobtracker.records.ApplicationLimitKind
import dev.fnc314.aijobtracker.records.ApplicationLimitRule
import dev.fnc314.aijobtracker.records.ApplicationLimitScope
import dev.fnc314.aijobtracker.records.ApplicationLimitTrigger
import dev.fnc314.aijobtracker.records.ApplicationPolicy
import dev.fnc314.aijobtracker.records.PolicyEnforcement

/**
 * Serializer and deserializer mapping between [ApplicationPolicy] proto3 messages
 * and Firestore/JSON document maps.
 */
public object ApplicationPolicyParser {
  /**
   * Parses a raw map (from Firestore or JSON) into an [ApplicationPolicy] proto message.
   */
  public fun fromMap(map: Map<String, Any?>): ApplicationPolicy {
    val builder = ApplicationPolicy.newBuilder()

    val rawRules = map["rules"] as? List<*>
    rawRules?.forEach { item ->
      val ruleMap = (item as? Map<*, *>)?.toStringKeyedMap() ?: return@forEach
      builder.addRules(ruleFromMap(ruleMap))
    }

    parseEnum<PolicyEnforcement>(
      raw = map["enforcement"] as? String,
      fallback = PolicyEnforcement.POLICY_ENFORCEMENT_UNSPECIFIED,
    ).let {
      builder.enforcement = it
    }

    (map["rawPolicyText"] as? String)?.let { builder.rawPolicyText = it }
    (map["sourceUrl"] as? String)?.let { builder.sourceUrl = it }
    (map["notes"] as? String)?.let { builder.notes = it }

    when (val verifiedAt = map["verifiedAt"]) {
      is String -> {
        runCatching { TimestampConverter.isoToTimestamp(verifiedAt) }
          .onSuccess { builder.verifiedAt = it }
      }

      is Timestamp -> {
        builder.verifiedAt = verifiedAt
      }
    }

    return builder.build()
  }

  /**
   * Serializes an [ApplicationPolicy] proto message into a map matching `tracker.schema.json`.
   */
  public fun toMap(policy: ApplicationPolicy): Map<String, Any> {
    val result = mutableMapOf<String, Any>()

    if (policy.rulesCount > 0) {
      result["rules"] = policy.rulesList.map(::ruleToMap)
    }
    if (policy.enforcement != PolicyEnforcement.POLICY_ENFORCEMENT_UNSPECIFIED &&
      policy.enforcement != PolicyEnforcement.UNRECOGNIZED
    ) {
      result["enforcement"] = policy.enforcement.name
    }
    if (policy.rawPolicyText.isNotBlank()) {
      result["rawPolicyText"] = policy.rawPolicyText
    }
    if (policy.sourceUrl.isNotBlank()) {
      result["sourceUrl"] = policy.sourceUrl
    }
    if (policy.hasVerifiedAt()) {
      result["verifiedAt"] = TimestampConverter.timestampToIso(policy.verifiedAt)
    }
    if (policy.notes.isNotBlank()) {
      result["notes"] = policy.notes
    }

    return result
  }

  private fun ruleFromMap(map: Map<*, *>): ApplicationLimitRule {
    val builder = ApplicationLimitRule.newBuilder()
    builder.kind = parseEnum(
      raw = map["kind"] as? String,
      fallback = ApplicationLimitKind.APPLICATION_LIMIT_KIND_UNSPECIFIED,
    )
    (map["maxApplications"] as? Number)?.let { builder.maxApplications = it.toInt() }
    (map["windowMonths"] as? Number)?.let { builder.windowMonths = it.toInt() }
    (map["windowDays"] as? Number)?.let { builder.windowDays = it.toInt() }
    builder.scope = parseEnum(
      raw = map["scope"] as? String,
      fallback = ApplicationLimitScope.APPLICATION_LIMIT_SCOPE_UNSPECIFIED,
    )
    builder.trigger = parseEnum(
      raw = map["trigger"] as? String,
      fallback = ApplicationLimitTrigger.APPLICATION_LIMIT_TRIGGER_UNSPECIFIED,
    )
    (map["description"] as? String)?.let { builder.description = it }
    (map["priority"] as? Number)?.let { builder.priority = it.toInt() }
    return builder.build()
  }

  private fun ruleToMap(rule: ApplicationLimitRule): Map<String, Any> {
    val map = mutableMapOf<String, Any>()
    if (rule.kind != ApplicationLimitKind.APPLICATION_LIMIT_KIND_UNSPECIFIED &&
      rule.kind != ApplicationLimitKind.UNRECOGNIZED
    ) {
      map["kind"] = rule.kind.name
    }
    if (rule.hasMaxApplications()) {
      map["maxApplications"] = rule.maxApplications
    }
    if (rule.hasWindowMonths()) {
      map["windowMonths"] = rule.windowMonths
    }
    if (rule.hasWindowDays()) {
      map["windowDays"] = rule.windowDays
    }
    if (rule.scope != ApplicationLimitScope.APPLICATION_LIMIT_SCOPE_UNSPECIFIED &&
      rule.scope != ApplicationLimitScope.UNRECOGNIZED
    ) {
      map["scope"] = rule.scope.name
    }
    if (rule.trigger != ApplicationLimitTrigger.APPLICATION_LIMIT_TRIGGER_UNSPECIFIED &&
      rule.trigger != ApplicationLimitTrigger.UNRECOGNIZED
    ) {
      map["trigger"] = rule.trigger.name
    }
    if (rule.description.isNotBlank()) {
      map["description"] = rule.description
    }
    map["priority"] = rule.priority
    return map
  }

  private inline fun <reified E : Enum<E>> parseEnum(raw: String?, fallback: E): E {
    if (raw.isNullOrBlank()) {
      return fallback
    }
    val upper = raw.uppercase()
    return runCatching { enumValueOf<E>(upper) }.getOrNull()
      ?: if (upper == "UNKNOWN" && E::class == PolicyEnforcement::class) {
        PolicyEnforcement.POLICY_ENFORCEMENT_UNKNOWN as E
      } else {
        fallback
      }
  }

  private fun Map<*, *>.toStringKeyedMap(): Map<String, Any?> = entries.mapNotNull { (key, value) ->
    (key as? String)?.let { it to value }
  }.toMap()
}
