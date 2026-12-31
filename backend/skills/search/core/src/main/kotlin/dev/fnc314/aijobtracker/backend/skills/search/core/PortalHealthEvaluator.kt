package dev.fnc314.aijobtracker.backend.skills.search.core

import dev.fnc314.aijobtracker.records.PortalHealthStatus
import dev.fnc314.aijobtracker.records.parser.PortalHealthReportRecord
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import dev.fnc314.aijobtracker.records.parser.wireKey
import io.ktor.client.plugins.ResponseException
import io.ktor.http.HttpStatusCode
import java.io.IOException

/**
 * Deterministic Step 4.75 health probe evaluator for portal search descriptors.
 *
 * Runs at most two lightweight queries (`sentinelQuery` followed by one `retryWord` probe if empty)
 * and distinguishes rate-limits/network blocks ([PortalHealthStatus.INCONCLUSIVE]) from degraded
 * schema extraction ([PortalHealthStatus.DEGRADED]) and broken feeds ([PortalHealthStatus.BROKEN]).
 */
public object PortalHealthEvaluator {
  private const val PROBE_LIMIT: Int = 5

  /**
   * Executes the Step 4.75 probe flow against [descriptor].
   *
   * @param descriptor Portal descriptor containing targets, probe terms, and search provider.
   * @return Canonical [PortalHealthReportRecord].
   */
  public suspend fun evaluate(descriptor: PortalSkillDescriptor): PortalHealthReportRecord {
    val sentinelResult = runProbe(descriptor, descriptor.sentinelQuery)
    if (sentinelResult.inconclusiveReason != null) {
      return report(
        descriptor = descriptor,
        status = PortalHealthStatus.INCONCLUSIVE,
        reason = sentinelResult.inconclusiveReason,
        probeQuery = descriptor.sentinelQuery,
        sampleCount = 0,
      )
    }

    if (sentinelResult.items.isNotEmpty()) {
      return classifySamples(
        descriptor = descriptor,
        probeQuery = descriptor.sentinelQuery,
        samples = sentinelResult.items,
      )
    }

    val retryResult = runProbe(descriptor, descriptor.retryWord)
    if (retryResult.inconclusiveReason != null) {
      return report(
        descriptor = descriptor,
        status = PortalHealthStatus.INCONCLUSIVE,
        reason = retryResult.inconclusiveReason,
        probeQuery = descriptor.retryWord,
        sampleCount = 0,
      )
    }

    return if (retryResult.items.isEmpty()) {
      report(
        descriptor = descriptor,
        status = PortalHealthStatus.BROKEN,
        reason =
        "Returned zero results for both sentinel '${descriptor.sentinelQuery}' " +
          "and retry '${descriptor.retryWord}'.",
        probeQuery = descriptor.retryWord,
        sampleCount = 0,
      )
    } else {
      classifySamples(
        descriptor = descriptor,
        probeQuery = descriptor.retryWord,
        samples = retryResult.items,
      )
    }
  }

  private suspend fun runProbe(descriptor: PortalSkillDescriptor, queryText: String): ProbeOutcome = try {
    val response = descriptor.searchProvider(
      PortalSearchQuery(
        query = queryText,
        targets = descriptor.defaultTargets,
        limit = PROBE_LIMIT,
      ),
    )
    ProbeOutcome(items = response.results)
  } catch (rateOrServer: ResponseException) {
    val code = rateOrServer.response.status
    val blocked =
      code == HttpStatusCode.TooManyRequests ||
        code == HttpStatusCode.Forbidden ||
        code == HttpStatusCode.Unauthorized
    val reasonPrefix = if (blocked) {
      "Rate-limited or blocked by portal"
    } else {
      "HTTP probe failure"
    }
    ProbeOutcome(inconclusiveReason = "$reasonPrefix (HTTP ${code.value}): ${rateOrServer.message}")
  } catch (ioError: IOException) {
    ProbeOutcome(inconclusiveReason = "Network transport error during probe: ${ioError.message}")
  } catch (stateError: IllegalStateException) {
    val msg = stateError.message.orEmpty()
    val inconclusive = msg.contains(
      "429",
    ) || msg.contains("rate", ignoreCase = true) || msg.contains("captcha", ignoreCase = true)
    if (inconclusive) {
      ProbeOutcome(inconclusiveReason = "Blocked or rate-limited probe: $msg")
    } else {
      throw stateError
    }
  }

  private fun classifySamples(
    descriptor: PortalSkillDescriptor,
    probeQuery: String,
    samples: List<ScrapedPostingRecord>,
  ): PortalHealthReportRecord {
    val malformedCount = samples.count { posting ->
      val primaryUrl = posting.links.canonicalApply.ifBlank { posting.links.source }
      posting.role.title.isBlank() || posting.company.name.isBlank() || primaryUrl.isBlank()
    }
    return if (malformedCount > 0) {
      report(
        descriptor = descriptor,
        status = PortalHealthStatus.DEGRADED,
        reason = "$malformedCount of ${samples.size} sample postings missing title, company, or URL.",
        probeQuery = probeQuery,
        sampleCount = samples.size,
      )
    } else {
      report(
        descriptor = descriptor,
        status = PortalHealthStatus.HEALTHY,
        reason = "",
        probeQuery = probeQuery,
        sampleCount = samples.size,
      )
    }
  }

  private fun report(
    descriptor: PortalSkillDescriptor,
    status: PortalHealthStatus,
    reason: String,
    probeQuery: String,
    sampleCount: Int,
  ): PortalHealthReportRecord = PortalHealthReportRecord(
    skillId = descriptor.id,
    status = status.wireKey,
    reason = reason,
    probeQuery = probeQuery,
    sampleCount = sampleCount,
  )

  /** Outcome of executing a portal health probe query, including any inconclusive reason. */
  private data class ProbeOutcome(
    /** Sample postings returned by the health probe query. */
    internal val items: List<ScrapedPostingRecord> = emptyList(),
    /** Diagnostic reason when the probe was rate-limited, blocked, or failed transport. */
    internal val inconclusiveReason: String? = null,
  )
}
