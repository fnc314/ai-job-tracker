package dev.fnc314.aijobtracker.records.parser

import com.google.protobuf.Timestamp
import dev.fnc314.aijobtracker.records.ApplicationChannel
import dev.fnc314.aijobtracker.records.ApplicationEligibility
import dev.fnc314.aijobtracker.records.CompanyMetrics
import dev.fnc314.aijobtracker.records.EligibilityStatus

/**
 * Serializer and deserializer mapping between [CompanyMetrics] proto3 messages
 * and Firestore/JSON document maps.
 */
public object CompanyMetricsParser {
  /**
   * Parses a raw map (from Firestore or JSON) into a strongly-typed [CompanyMetrics] proto message.
   */
  public fun fromMap(map: Map<String, Any?>): CompanyMetrics {
    val builder = CompanyMetrics.newBuilder()

    parseCounts(map["counts"])?.let { builder.counts = it }
    parsePercentages(map["percentages"])?.let { builder.percentages = it }
    (map["averageFitScore"] as? Number)?.let { builder.averageFitScore = it.toInt() }
    parseSalaryRange(map["salaryRange"])?.let { builder.salaryRange = it }
    parsePrimaryChannel(map["primaryChannel"])?.let { builder.primaryChannel = it }
    (map["locations"] as? List<*>)?.filterIsInstance<String>()?.let { builder.addAllLocations(it) }
    parseLastCalculatedAt(map["lastCalculatedAt"])?.let { builder.lastCalculatedAt = it }
    (map["applicationEligibility"] as? Map<*, *>)?.let {
      builder.applicationEligibility = parseEligibility(it)
    }

    return builder.build()
  }

  private fun parseCounts(raw: Any?): CompanyMetrics.Counts? {
    val map = raw as? Map<*, *> ?: return null
    val builder = CompanyMetrics.Counts.newBuilder()
    (map["draft"] as? Number)?.let { builder.draft = it.toInt() }
    (map["submitted"] as? Number)?.let { builder.submitted = it.toInt() }
    (map["interviewing"] as? Number)?.let { builder.interviewing = it.toInt() }
    (map["offer"] as? Number)?.let { builder.offer = it.toInt() }
    (map["rejected"] as? Number)?.let { builder.rejected = it.toInt() }
    (map["total"] as? Number)?.let { builder.total = it.toInt() }
    return builder.build()
  }

  private fun parsePercentages(raw: Any?): CompanyMetrics.Percentages? {
    val map = raw as? Map<*, *> ?: return null
    val builder = CompanyMetrics.Percentages.newBuilder()
    (map["draft"] as? Number)?.let { builder.draft = it.toFloat() }
    (map["submitted"] as? Number)?.let { builder.submitted = it.toFloat() }
    (map["interviewing"] as? Number)?.let { builder.interviewing = it.toFloat() }
    (map["offer"] as? Number)?.let { builder.offer = it.toFloat() }
    (map["rejected"] as? Number)?.let { builder.rejected = it.toFloat() }
    return builder.build()
  }

  private fun parseSalaryRange(raw: Any?): CompanyMetrics.SalaryRange? {
    val map = raw as? Map<*, *> ?: return null
    val builder = CompanyMetrics.SalaryRange.newBuilder()
    (map["min"] as? Number)?.let { builder.min = it.toDouble() }
    (map["max"] as? Number)?.let { builder.max = it.toDouble() }
    (map["currency"] as? String)?.let { builder.currency = it }
    (map["display"] as? String)?.let { builder.display = it }
    return builder.build()
  }

  private fun parsePrimaryChannel(raw: Any?): ApplicationChannel? {
    val channelName = (raw as? String)?.takeIf { it.isNotBlank() } ?: return null
    return try {
      ApplicationChannel.valueOf(channelName.uppercase())
    } catch (_: IllegalArgumentException) {
      ApplicationChannel.APPLICATION_CHANNEL_UNSPECIFIED
    }
  }

  private fun parseLastCalculatedAt(raw: Any?): Timestamp? = when (raw) {
    is String -> {
      try {
        TimestampConverter.isoToTimestamp(raw)
      } catch (_: Exception) {
        null
      }
    }

    is Timestamp -> {
      raw
    }

    else -> {
      null
    }
  }

  /**
   * Serializes a [CompanyMetrics] proto message into a map matching tracker.schema.json.
   */
  public fun toMap(metrics: CompanyMetrics): Map<String, Any> {
    val result = mutableMapOf<String, Any>()

    if (metrics.hasCounts()) {
      val counts = metrics.counts
      result["counts"] =
        mapOf(
          "draft" to counts.draft,
          "submitted" to counts.submitted,
          "interviewing" to counts.interviewing,
          "offer" to counts.offer,
          "rejected" to counts.rejected,
          "total" to counts.total,
        )
    }

    if (metrics.hasPercentages()) {
      val percentages = metrics.percentages
      result["percentages"] =
        mapOf(
          "draft" to percentages.draft,
          "submitted" to percentages.submitted,
          "interviewing" to percentages.interviewing,
          "offer" to percentages.offer,
          "rejected" to percentages.rejected,
        )
    }

    if (metrics.hasAverageFitScore()) {
      result["averageFitScore"] = metrics.averageFitScore
    }

    if (metrics.hasSalaryRange()) {
      val salary = metrics.salaryRange
      val salaryMap = mutableMapOf<String, Any>()
      if (salary.hasMin()) {
        salaryMap["min"] = salary.min
      }
      if (salary.hasMax()) {
        salaryMap["max"] = salary.max
      }
      if (salary.currency.isNotBlank()) {
        salaryMap["currency"] = salary.currency
      }
      salaryMap["display"] = salary.display
      result["salaryRange"] = salaryMap
    }

    if (metrics.primaryChannel != ApplicationChannel.APPLICATION_CHANNEL_UNSPECIFIED &&
      metrics.primaryChannel != ApplicationChannel.UNRECOGNIZED
    ) {
      result["primaryChannel"] = metrics.primaryChannel.name
    }

    if (metrics.locationsCount > 0) {
      result["locations"] = metrics.locationsList
    }

    if (metrics.hasLastCalculatedAt()) {
      result["lastCalculatedAt"] = TimestampConverter.timestampToIso(metrics.lastCalculatedAt)
    }

    if (metrics.hasApplicationEligibility()) {
      result["applicationEligibility"] = eligibilityToMap(metrics.applicationEligibility)
    }

    return result
  }

  private fun parseEligibility(map: Map<*, *>): ApplicationEligibility {
    val builder = ApplicationEligibility.newBuilder()
    val statusStr = map["status"] as? String
    if (!statusStr.isNullOrBlank()) {
      val upper = statusStr.uppercase()
      builder.status = if (upper == "UNKNOWN") {
        EligibilityStatus.ELIGIBILITY_STATUS_UNKNOWN
      } else {
        runCatching { EligibilityStatus.valueOf(upper) }
          .getOrDefault(EligibilityStatus.ELIGIBILITY_STATUS_UNSPECIFIED)
      }
    }
    (map["isEligibleNow"] as? Boolean)?.let { builder.isEligibleNow = it }
    when (val soonest = map["soonestEligibleAt"]) {
      is String -> {
        runCatching { TimestampConverter.isoToTimestamp(soonest) }
          .onSuccess { builder.soonestEligibleAt = it }
      }

      is Timestamp -> {
        builder.soonestEligibleAt = soonest
      }
    }
    (map["usedSlots"] as? Number)?.let { builder.usedSlots = it.toInt() }
    (map["maxSlots"] as? Number)?.let { builder.maxSlots = it.toInt() }
    (map["remainingSlots"] as? Number)?.let { builder.remainingSlots = it.toInt() }
    (map["blockingRuleSummary"] as? String)?.let { builder.blockingRuleSummary = it }
    (map["verifiedSubmissionCount"] as? Number)?.let { builder.verifiedSubmissionCount = it.toInt() }
    (map["unverifiedSubmissionIds"] as? List<*>)?.filterIsInstance<String>()?.let {
      builder.addAllUnverifiedSubmissionIds(it)
    }
    (map["timestampMismatchIds"] as? List<*>)?.filterIsInstance<String>()?.let {
      builder.addAllTimestampMismatchIds(it)
    }
    when (val evaluatedAt = map["evaluatedAt"]) {
      is String -> {
        runCatching { TimestampConverter.isoToTimestamp(evaluatedAt) }
          .onSuccess { builder.evaluatedAt = it }
      }

      is Timestamp -> {
        builder.evaluatedAt = evaluatedAt
      }
    }
    return builder.build()
  }

  private fun eligibilityToMap(eligibility: ApplicationEligibility): Map<String, Any> {
    val map = mutableMapOf<String, Any>()
    if (eligibility.status != EligibilityStatus.ELIGIBILITY_STATUS_UNSPECIFIED &&
      eligibility.status != EligibilityStatus.UNRECOGNIZED
    ) {
      map["status"] = eligibility.status.name
    }
    map["isEligibleNow"] = eligibility.isEligibleNow
    if (eligibility.hasSoonestEligibleAt()) {
      map["soonestEligibleAt"] = TimestampConverter.timestampToIso(eligibility.soonestEligibleAt)
    }
    if (eligibility.hasUsedSlots()) {
      map["usedSlots"] = eligibility.usedSlots
    }
    if (eligibility.hasMaxSlots()) {
      map["maxSlots"] = eligibility.maxSlots
    }
    if (eligibility.hasRemainingSlots()) {
      map["remainingSlots"] = eligibility.remainingSlots
    }
    if (eligibility.blockingRuleSummary.isNotBlank()) {
      map["blockingRuleSummary"] = eligibility.blockingRuleSummary
    }
    map["verifiedSubmissionCount"] = eligibility.verifiedSubmissionCount
    if (eligibility.unverifiedSubmissionIdsCount > 0) {
      map["unverifiedSubmissionIds"] = eligibility.unverifiedSubmissionIdsList
    }
    if (eligibility.timestampMismatchIdsCount > 0) {
      map["timestampMismatchIds"] = eligibility.timestampMismatchIdsList
    }
    if (eligibility.hasEvaluatedAt()) {
      map["evaluatedAt"] = TimestampConverter.timestampToIso(eligibility.evaluatedAt)
    }
    return map
  }
}
