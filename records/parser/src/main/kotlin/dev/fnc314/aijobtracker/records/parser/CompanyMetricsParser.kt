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
  @Suppress("UNCHECKED_CAST", "LongMethod", "CyclomaticComplexMethod")
  public fun fromMap(map: Map<String, Any?>): CompanyMetrics {
    val builder = CompanyMetrics.newBuilder()

    val countsMap = map["counts"] as? Map<String, Any?>
    if (countsMap != null) {
      val countsBuilder = CompanyMetrics.Counts.newBuilder()
      (countsMap["draft"] as? Number)?.let { countsBuilder.draft = it.toInt() }
      (countsMap["submitted"] as? Number)?.let { countsBuilder.submitted = it.toInt() }
      (countsMap["interviewing"] as? Number)?.let { countsBuilder.interviewing = it.toInt() }
      (countsMap["offer"] as? Number)?.let { countsBuilder.offer = it.toInt() }
      (countsMap["rejected"] as? Number)?.let { countsBuilder.rejected = it.toInt() }
      (countsMap["total"] as? Number)?.let { countsBuilder.total = it.toInt() }
      builder.counts = countsBuilder.build()
    }

    val percentagesMap = map["percentages"] as? Map<String, Any?>
    if (percentagesMap != null) {
      val percentagesBuilder = CompanyMetrics.Percentages.newBuilder()
      (percentagesMap["draft"] as? Number)?.let { percentagesBuilder.draft = it.toFloat() }
      (percentagesMap["submitted"] as? Number)?.let { percentagesBuilder.submitted = it.toFloat() }
      (percentagesMap["interviewing"] as? Number)?.let { percentagesBuilder.interviewing = it.toFloat() }
      (percentagesMap["offer"] as? Number)?.let { percentagesBuilder.offer = it.toFloat() }
      (percentagesMap["rejected"] as? Number)?.let { percentagesBuilder.rejected = it.toFloat() }
      builder.percentages = percentagesBuilder.build()
    }

    (map["averageFitScore"] as? Number)?.let {
      builder.averageFitScore = it.toInt()
    }

    val salaryRangeMap = map["salaryRange"] as? Map<String, Any?>
    if (salaryRangeMap != null) {
      val salaryBuilder = CompanyMetrics.SalaryRange.newBuilder()
      (salaryRangeMap["min"] as? Number)?.let { salaryBuilder.min = it.toDouble() }
      (salaryRangeMap["max"] as? Number)?.let { salaryBuilder.max = it.toDouble() }
      (salaryRangeMap["currency"] as? String)?.let { salaryBuilder.currency = it }
      (salaryRangeMap["display"] as? String)?.let { salaryBuilder.display = it }
      builder.salaryRange = salaryBuilder.build()
    }

    val primaryChannelStr = map["primaryChannel"] as? String
    if (!primaryChannelStr.isNullOrBlank()) {
      val channel =
        try {
          ApplicationChannel.valueOf(primaryChannelStr.uppercase())
        } catch (_: IllegalArgumentException) {
          ApplicationChannel.APPLICATION_CHANNEL_UNSPECIFIED
        }
      builder.primaryChannel = channel
    }

    val locationsList = (map["locations"] as? List<*>)?.filterIsInstance<String>()
    if (locationsList != null) {
      builder.addAllLocations(locationsList)
    }

    val lastCalc = map["lastCalculatedAt"]
    when (lastCalc) {
      is String -> {
        try {
          builder.lastCalculatedAt = TimestampConverter.isoToTimestamp(lastCalc)
        } catch (_: Exception) {
          // Ignore unparseable date
        }
      }

      is Timestamp -> {
        builder.lastCalculatedAt = lastCalc
      }
    }

    val eligibilityMap = map["applicationEligibility"] as? Map<String, Any?>
    if (eligibilityMap != null) {
      builder.applicationEligibility = parseEligibility(eligibilityMap)
    }

    return builder.build()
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
      if (salary.hasMin()) salaryMap["min"] = salary.min
      if (salary.hasMax()) salaryMap["max"] = salary.max
      if (salary.currency.isNotBlank()) salaryMap["currency"] = salary.currency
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

  private fun parseEligibility(map: Map<String, Any?>): ApplicationEligibility {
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
      is String -> runCatching { TimestampConverter.isoToTimestamp(soonest) }
        .onSuccess { builder.soonestEligibleAt = it }

      is Timestamp -> builder.soonestEligibleAt = soonest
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
      is String -> runCatching { TimestampConverter.isoToTimestamp(evaluatedAt) }
        .onSuccess { builder.evaluatedAt = it }

      is Timestamp -> builder.evaluatedAt = evaluatedAt
    }
    return builder.build()
  }

  @Suppress("CyclomaticComplexMethod")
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
    if (eligibility.hasUsedSlots()) map["usedSlots"] = eligibility.usedSlots
    if (eligibility.hasMaxSlots()) map["maxSlots"] = eligibility.maxSlots
    if (eligibility.hasRemainingSlots()) map["remainingSlots"] = eligibility.remainingSlots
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
