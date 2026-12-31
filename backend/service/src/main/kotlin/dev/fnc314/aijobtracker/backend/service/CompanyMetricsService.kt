package dev.fnc314.aijobtracker.backend.service

import com.google.cloud.Timestamp
import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.FirestoreException
import com.google.cloud.firestore.Query
import com.google.cloud.firestore.SetOptions
import com.google.firebase.FirebaseException
import dev.fnc314.aijobtracker.backend.BackendBootstrap
import dev.fnc314.aijobtracker.records.ApplicationChannel
import dev.fnc314.aijobtracker.records.CompanyMetrics
import dev.fnc314.aijobtracker.records.parser.ApplicationPolicyParser
import dev.fnc314.aijobtracker.records.parser.CompanyMetricsParser
import dev.fnc314.aijobtracker.records.parser.DocumentIdGenerator
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.ExecutionException
import com.google.protobuf.Timestamp as ProtoTimestamp

private const val SALARY_THOUSANDS_DIVISOR: Double = 1000.0
private const val ZERO_PERCENT: Float = 0f
private const val UNIT_FLOAT: Float = 1f

/**
 * Handles company metrics aggregation, logo migration, proposal expiration, and routine sweeps.
 */
internal object CompanyMetricsService {
  private val draftStatuses = setOf("DRAFTING", "DRAFTED", "RANKED", "LEAD", "DRAFT")
  private val submittedStatuses = setOf("SUBMITTED", "APPLIED", "NO_RESPONSE")
  private val interviewingStatuses = setOf("INTERVIEWING", "INTERVIEW", "RECRUITER_SCREENED")
  private val offerStatuses = setOf(
    "OFFER",
    "OFFER_EXPECTED",
    "NEGOTIATING_PRE_OFFER",
    "NEGOTIATING_POST_OFFER",
    "HIRED",
    "OFFER_DECLINED",
  )
  private val rejectedStatuses = setOf("REJECTED", "APPLICATION_WITHDRAWN", "PULLED")

  /** Marks `PENDING` proposals older than [expirationDays] as `EXPIRED` and returns the expired count. */
  internal fun expireStaleProposals(expirationDays: Long): Int {
    val db = BackendBootstrap.remoteDatabase
    val cutoff = Timestamp.ofTimeSecondsAndNanos(
      Instant.now().minus(expirationDays, ChronoUnit.DAYS).epochSecond,
      0,
    )
    val proposals = db.collection("pending-proposals")
      .whereEqualTo("state", "PENDING")
      .whereLessThan("createdAt", cutoff)
      .get()
      .get()

    val now = Timestamp.now()
    for (doc in proposals.documents) {
      doc.reference.update(mapOf("state" to "EXPIRED", "updatedAt" to now)).get()
    }
    return proposals.documents.size
  }

  /** Marks due `PENDING` sync requests as `DONE` and returns the number of processed requests. */
  internal fun processDueSyncs(): Int {
    val db = BackendBootstrap.remoteDatabase
    val now = Timestamp.now()
    val syncs = db.collection("sync-requests")
      .whereEqualTo("state", "PENDING")
      .whereLessThanOrEqualTo("dueAt", now)
      .get()
      .get()

    for (doc in syncs.documents) {
      doc.reference.update(mapOf("state" to "DONE", "processedAt" to now)).get()
    }
    return syncs.documents.size
  }

  /** Normalizes flat legacy company logo fields into the bundled nested `logo` map structure. */
  internal fun migrateCompanyLogos(dryRun: Boolean): Map<String, Any> {
    val db = BackendBootstrap.remoteDatabase
    val companies = db.collection("companies").get().get().documents
    var updatedCount = 0
    var skippedCount = 0

    for (doc in companies) {
      val bundledLogo = extractBundledLogo(doc.data)
      val existingFallback = doc.data["logoFallbackUrl"] as? String
      val fallbackUrl = if (existingFallback.isNullOrBlank()) {
        CompanyLogoFallback.resolveFallbackUrl(
          website = doc.data["website"] as? String,
          logoUrl = (doc.data["logoUrl"] as? String) ?: (bundledLogo?.get("url") as? String),
        )
      } else {
        null
      }

      if (bundledLogo == null && fallbackUrl == null) {
        skippedCount++
      } else {
        if (!dryRun) {
          val updates = mutableMapOf<String, Any>()
          if (bundledLogo != null) {
            updates["logo"] = bundledLogo
          }
          if (fallbackUrl != null) {
            updates["logoFallbackUrl"] = fallbackUrl
          }
          doc.reference.set(updates, SetOptions.merge()).get()
        }
        updatedCount++
      }
    }

    return mapOf(
      "status" to "SUCCESS",
      "dryRun" to dryRun,
      "totalProcessed" to companies.size,
      "updatedCount" to updatedCount,
      "skippedCount" to skippedCount,
    )
  }

  private fun extractBundledLogo(data: Map<String, Any?>): Map<String, Any>? {
    val existingLogoMap = data["logo"] as? Map<*, *>
    val flatUrl = data["logoUrl"] as? String
    if (flatUrl.isNullOrBlank() && existingLogoMap == null) {
      return null
    }

    val url = (existingLogoMap?.get("url") as? String) ?: flatUrl.orEmpty()

    return mapOf(
      "url" to url,
      "format" to (logoString(existingLogoMap, data, "format", "logoFormat", "logo_format") ?: "UNKNOWN").uppercase(),
      "width" to logoDimension(existingLogoMap, data, "width", "logoWidth", "logo_width"),
      "height" to logoDimension(existingLogoMap, data, "height", "logoHeight", "logo_height"),
      "shape" to (logoString(existingLogoMap, data, "shape", "logoShape", "logo_shape") ?: "UNKNOWN").uppercase(),
      "fetchedAt" to fetchedAt(existingLogoMap, data),
    )
  }

  private fun logoString(
    existingLogoMap: Map<*, *>?,
    data: Map<String, Any?>,
    nestedKey: String,
    camelCaseKey: String,
    snakeCaseKey: String,
  ): String? = (existingLogoMap?.get(nestedKey) as? String)
    ?: (data[camelCaseKey] as? String)
    ?: (data[snakeCaseKey] as? String)

  private fun logoDimension(
    existingLogoMap: Map<*, *>?,
    data: Map<String, Any?>,
    nestedKey: String,
    camelCaseKey: String,
    snakeCaseKey: String,
  ): Int = (
    (existingLogoMap?.get(nestedKey) as? Number)
      ?: (data[camelCaseKey] as? Number)
      ?: (data[snakeCaseKey] as? Number)
    )?.toInt() ?: 0

  private fun fetchedAt(existingLogoMap: Map<*, *>?, data: Map<String, Any?>): String {
    val raw = existingLogoMap?.get("fetchedAt") ?: data["logoFetchedAt"] ?: data["logo_fetched_at"]
    return when (raw) {
      is Timestamp -> raw.toDate().toInstant().toString()
      is String -> raw
      else -> Timestamp.now().toDate().toInstant().toString()
    }
  }

  /** Aggregates status counts, percentages, salary ranges, fit scores, and channels for [applications]. */
  internal fun calculateMetricsForApplications(applications: List<Map<String, Any?>>): Map<String, Any> {
    val accumulator = MetricsAccumulator()
    applications.forEach(accumulator::record)
    return accumulator.toMetricsMap()
  }

  private class MetricsAccumulator {
    private var draft: Int = 0
    private var submitted: Int = 0
    private var interviewing: Int = 0
    private var offer: Int = 0
    private var rejected: Int = 0
    private val fitScores = mutableListOf<Int>()
    private var minSalary: Double? = null
    private var maxSalary: Double? = null
    private var salaryCurrency: String = "USD"
    private val channelCounts = mutableMapOf<String, Int>()
    private val locations = linkedSetOf<String>()

    /** Incorporates status, fit rating, compensation, channel, and location from [app] into accumulators. */
    internal fun record(app: Map<String, Any?>) {
      recordStatus((app["status"] as? String)?.uppercase().orEmpty())
      recordFitRating(app)
      recordCompensation(app)
      recordChannel(app)
      val loc = extractLocationString(app["location"])
      if (!loc.isNullOrBlank()) {
        locations.add(loc)
      }
    }

    private fun extractLocationString(raw: Any?): String? = when (raw) {
      is String -> raw.trim().takeIf { it.isNotBlank() }
      is Map<*, *> -> extractLocationMapString(raw)
      else -> null
    }

    private fun extractLocationMapString(raw: Map<*, *>): String? {
      val parts = listOfNotNull(
        (raw["city"] as? String)?.trim()?.takeIf { it.isNotBlank() },
        (raw["region"] as? String)?.trim()?.takeIf { it.isNotBlank() },
        (raw["country"] as? String)?.trim()?.takeIf { it.isNotBlank() },
      ).distinct()
      return parts.joinToString(", ").ifBlank {
        (raw["raw"] as? String)?.trim()?.takeIf { it.isNotBlank() }
          ?: (raw["roleLocation"] as? String)?.trim()?.takeIf { it.isNotBlank() }
      }
    }

    private fun recordStatus(status: String) {
      when (status) {
        in draftStatuses -> draft++
        in submittedStatuses -> submitted++
        in interviewingStatuses -> interviewing++
        in offerStatuses -> offer++
        in rejectedStatuses -> rejected++
        else -> draft++
      }
    }

    private fun recordFitRating(app: Map<String, Any?>) {
      val fitRating = (app["fitRating"] as? Number)?.toInt() ?: (app["fitScore"] as? Number)?.toInt()
      if (fitRating != null && fitRating >= 0) {
        fitScores.add(fitRating)
      }
    }

    private fun recordCompensation(app: Map<String, Any?>) {
      val compMap = app["compensation"] as? Map<*, *>
      val appMin = (compMap?.get("min") as? Number)?.toDouble() ?: (app["compensationMin"] as? Number)?.toDouble()
      val appMax = (compMap?.get("max") as? Number)?.toDouble() ?: (app["compensationMax"] as? Number)?.toDouble()
      val appCurrency = (compMap?.get("currency") as? String) ?: (app["compensationCurrency"] as? String)
      if (!appCurrency.isNullOrBlank()) {
        salaryCurrency = appCurrency
      }
      if (appMin != null && appMin > 0) {
        minSalary = minSalary?.let { minOf(it, appMin) } ?: appMin
      }
      if (appMax != null && appMax > 0) {
        maxSalary = maxSalary?.let { maxOf(it, appMax) } ?: appMax
      }
    }

    private fun recordChannel(app: Map<String, Any?>) {
      val channelStr = (app["channel"] as? String)?.uppercase()
      if (!channelStr.isNullOrBlank()) {
        val cleanChannel = channelStr.removePrefix("CHANNEL:")
        channelCounts[cleanChannel] = (channelCounts[cleanChannel] ?: 0) + 1
      }
    }

    /** Serializes the accumulated company metrics into a Firestore-compatible map representation. */
    private fun ratio(
      count: Int,
      total: Int,
      divisor: Float,
    ): Float = if (total > 0) {
      count / divisor
    } else {
      ZERO_PERCENT
    }

    /** Converts accumulated company metrics into a Firestore-compatible map. */
    internal fun toMetricsMap(): Map<String, Any> {
      val total = draft + submitted + interviewing + offer + rejected
      val divisor = if (total > 0) {
        total.toFloat()
      } else {
        UNIT_FLOAT
      }
      val primaryChannel = channelCounts.maxByOrNull { it.value }?.key ?: "DIRECT"
      val channelEnum = enumValues<ApplicationChannel>().firstOrNull { it.name == primaryChannel }
        ?: ApplicationChannel.DIRECT

      val protoBuilder = CompanyMetrics.newBuilder()
        .setCounts(
          CompanyMetrics.Counts.newBuilder()
            .setDraft(draft)
            .setSubmitted(submitted)
            .setInterviewing(interviewing)
            .setOffer(offer)
            .setRejected(rejected)
            .setTotal(total)
            .build(),
        )
        .setPercentages(
          CompanyMetrics.Percentages.newBuilder()
            .setDraft(ratio(draft, total, divisor))
            .setSubmitted(ratio(submitted, total, divisor))
            .setInterviewing(ratio(interviewing, total, divisor))
            .setOffer(ratio(offer, total, divisor))
            .setRejected(ratio(rejected, total, divisor))
            .build(),
        )
        .setSalaryRange(
          CompanyMetrics.SalaryRange.newBuilder()
            .setCurrency(salaryCurrency)
            .setDisplay(formatSalaryDisplay(minSalary, maxSalary, salaryCurrency))
            .apply {
              minSalary?.let(::setMin)
              maxSalary?.let(::setMax)
            }
            .build(),
        )
        .addAllLocations(locations)
        .setLastCalculatedAt(
          ProtoTimestamp.newBuilder()
            .setSeconds(Instant.now().epochSecond)
            .setNanos(0)
            .build(),
        )
        .setPrimaryChannel(channelEnum)

      if (fitScores.isNotEmpty()) {
        protoBuilder.setAverageFitScore(fitScores.average().toInt())
      }
      return CompanyMetricsParser.toMap(protoBuilder.build())
    }
  }

  private fun formatSalaryDisplay(
    min: Double?,
    max: Double?,
    currency: String,
  ): String {
    val symbol = if (currency.equals("USD", ignoreCase = true)) {
      "$"
    } else {
      "$currency "
    }
    return when {
      min != null && max != null && min != max -> "$symbol${formatNumber(min)} - $symbol${formatNumber(max)}"
      min != null -> "$symbol${formatNumber(min)}"
      max != null -> "$symbol${formatNumber(max)}"
      else -> ""
    }
  }

  private fun formatNumber(num: Double): String = if (num >= SALARY_THOUSANDS_DIVISOR) {
    val inK = num / SALARY_THOUSANDS_DIVISOR
    if (inK == inK.toLong().toDouble()) {
      "${inK.toLong()}k"
    } else {
      String.format(Locale.ROOT, "%.1fk", inK)
    }
  } else {
    num.toLong().toString()
  }

  /** Recomputes metrics and eligibility for [targetCompanyId] (or all companies when `null`). */
  internal fun recalculateCompanyMetrics(targetCompanyId: String?): Map<String, Any> {
    val db = BackendBootstrap.remoteDatabase
    var query = db.collection("applications") as Query
    if (!targetCompanyId.isNullOrBlank()) {
      query = query.whereEqualTo("companyId", targetCompanyId)
    }

    val appsByCompany = query.get().get().documents.groupBy(::resolveCompanySlug)
    val emailMaps = db.collection("emails").get().get().documents.map { document ->
      document.data.toMutableMap().apply { put("id", document.id) }.toMap()
    }
    val companyIds = (
      appsByCompany.keys + listOfNotNull(
        targetCompanyId?.takeIf(String::isNotBlank)?.let { DocumentIdGenerator.slug(it, fallback = it) },
      )
      ).filterNot { it == "unknown" }.distinct().sorted()
    var companiesUpdated = 0
    for (companyId in companyIds) {
      recalculateSingleCompany(db, companyId, appsByCompany[companyId].orEmpty(), emailMaps)
      companiesUpdated++
    }

    return mapOf(
      "status" to "SUCCESS",
      "companiesUpdated" to companiesUpdated,
      "targetCompanyId" to (targetCompanyId ?: "ALL"),
      "timestamp" to Timestamp.now().toString(),
    )
  }

  private fun recalculateSingleCompany(
    db: com.google.cloud.firestore.Firestore,
    companyId: String,
    docs: List<DocumentSnapshot>,
    emailMaps: List<Map<String, Any?>>,
  ) {
    val companyReference = db.collection("companies").document(companyId)
    val companyDocument = companyReference.get().get()
    val rawPolicy = companyDocument.get("applicationPolicy") as? Map<*, *>
    val policy = rawPolicy?.let { raw ->
      val policyMap = raw.entries.mapNotNull { (key, value) ->
        (key as? String)?.let { it to value }
      }.toMap()
      ApplicationPolicyParser.fromMap(policyMap)
    }
    val applications = docs.map { document ->
      document.data.orEmpty().toMutableMap().apply { put("id", document.id) }
    }
    val now = Instant.now()
    val validation = SubmissionEmailValidator.validate(applications, emailMaps)
    val eligibility = ApplicationEligibilityEvaluator.evaluate(policy, applications, now)
      .toBuilder()
      .setVerifiedSubmissionCount(validation.verifiedSubmissionCount)
      .addAllUnverifiedSubmissionIds(validation.unverifiedSubmissionIds)
      .addAllTimestampMismatchIds(validation.timestampMismatchIds)
      .build()
    val metricsMap = CompanyMetricsParser.fromMap(calculateMetricsForApplications(applications))
      .toBuilder()
      .setApplicationEligibility(eligibility)
      .build()
      .let(CompanyMetricsParser::toMap)
    val companyName = docs.firstOrNull()?.getString("company")
      ?: companyDocument.getString("name")
      ?: companyId
    companyReference.set(
      mapOf(
        "companyId" to companyId,
        "name" to companyName,
        "metrics" to metricsMap,
        "updatedAt" to Timestamp.now(),
      ),
      SetOptions.merge(),
    ).get()
  }

  private fun resolveCompanySlug(doc: DocumentSnapshot): String {
    val rawCompanyId = doc.getString("companyId")?.takeIf { it.isNotBlank() }
    val rawCompanyName = doc.getString("company")?.takeIf { it.isNotBlank() }
    return when {
      rawCompanyId != null -> DocumentIdGenerator.slug(rawCompanyId, fallback = rawCompanyId)
      rawCompanyName != null -> DocumentIdGenerator.slug(rawCompanyName, fallback = "unknown")
      else -> "unknown"
    }
  }

  /** Executes periodic proposal expiration, due sync processing, and global company metrics recalculation. */
  internal fun performRoutineSweep(): Map<String, Any> {
    val expiredCount = runSweepStep("expireStaleProposals") { expireStaleProposals(DEFAULT_PROPOSAL_EXPIRATION_DAYS) }
    val syncCount = runSweepStep("processDueSyncs") { processDueSyncs() }
    val metricsResult = recalculateCompanyMetrics(null)

    val sweepTimestamp = Timestamp.now()
    BackendBootstrap.remoteDatabase.collection("meta").document("sync").set(
      mapOf(
        "lastSweepAt" to sweepTimestamp,
        "staleProposalsExpired" to expiredCount,
        "dueSyncsProcessed" to syncCount,
        "companiesMetricsUpdated" to metricsResult["companiesUpdated"],
        "actor" to "CLOUD_RUN_SWEEP",
      ),
      SetOptions.merge(),
    ).get()

    return mapOf(
      "status" to "SUCCESS",
      "message" to "Routine sweep completed successfully",
      "sweepAt" to sweepTimestamp.toString(),
      "staleProposalsExpired" to expiredCount,
      "dueSyncsProcessed" to syncCount,
      "companiesMetricsUpdated" to (metricsResult["companiesUpdated"] ?: 0),
    )
  }

  private inline fun runSweepStep(stepName: String, block: () -> Int): Int = try {
    block()
  } catch (e: FirestoreException) {
    println("Warning: $stepName in routine sweep: ${e.message}")
    0
  } catch (e: FirebaseException) {
    println("Warning: $stepName in routine sweep: ${e.message}")
    0
  } catch (e: ExecutionException) {
    println("Warning: $stepName in routine sweep: ${e.message}")
    0
  } catch (e: InterruptedException) {
    Thread.currentThread().interrupt()
    println("Warning: $stepName in routine sweep: ${e.message}")
    0
  } catch (e: IllegalArgumentException) {
    println("Warning: $stepName in routine sweep: ${e.message}")
    0
  } catch (e: IllegalStateException) {
    println("Warning: $stepName in routine sweep: ${e.message}")
    0
  }

  private const val DEFAULT_PROPOSAL_EXPIRATION_DAYS: Long = 14L
}
