package dev.fnc314.aijobtracker.backend.scraping

import dev.fnc314.aijobtracker.backend.skills.search.core.PortalHealthEvaluator
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSearchQuery
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSkillDescriptor
import dev.fnc314.aijobtracker.records.parser.PortalDetailResponseRecord
import dev.fnc314.aijobtracker.records.parser.PortalHealthReportRecord
import dev.fnc314.aijobtracker.records.parser.PortalSearchResponseRecord
import dev.fnc314.aijobtracker.records.parser.ScrapedPostingRecord
import dev.fnc314.aijobtracker.records.parser.SkillDescriptorRecord
import dev.fnc314.aijobtracker.records.parser.SkillId
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.io.IOException

/**
 * Aggregated outcome of an isolated concurrent multi-portal search batch.
 */
public data class ScrapeBatchResult(
  /** Portals requested for execution. */
  public val requested: List<SkillId.Search>,
  /** Portals that completed without error. */
  public val succeeded: List<SkillId.Search>,
  /** Portals that failed with diagnostic error reasons. */
  public val failed: Map<SkillId.Search, String>,
  /** Combined raw postings emitted across succeeded portals. */
  public val postings: List<ScrapedPostingRecord>,
)

/**
 * Registry-driven portal scraping service unifying single-portal queries, isolated concurrent
 * multi-portal fan-out, detail lookups, and Step 4.75 health probes.
 */
public class JobScraperService(
  /** Registry of portal descriptors executable by this service. */
  public val registry: PortalSkillRegistry = PortalSkillRegistry.defaultRegistry(),
) {
  /**
   * Executes a single-portal search query against [id].
   *
   * @param id Strongly typed portal identifier.
   * @param query Unified typed search query.
   * @return Canonical [PortalSearchResponseRecord].
   * @throws IllegalArgumentException if [id] is not registered.
   */
  public suspend fun searchPortal(id: SkillId.Search, query: PortalSearchQuery): PortalSearchResponseRecord {
    val descriptor = requireDescriptor(id)
    return descriptor.searchProvider(query)
  }

  /**
   * Fans out [query] concurrently across [portals] (or all registered portals when null/empty)
   * with strict per-portal failure isolation so one portal outage never aborts the batch.
   *
   * @param query Unified typed search query.
   * @param portals Optional subset of portals to run.
   * @param onPortalComplete Invoked with the portal ID and optional failure reason when each portal
   *   search completes.
   * @return [ScrapeBatchResult] summarizing requested, succeeded, failed, and discovered postings.
   */
  public suspend fun searchAll(
    query: PortalSearchQuery,
    portals: Set<SkillId.Search>? = null,
    onPortalComplete: suspend (SkillId.Search, String?) -> Unit = { _, _ -> },
  ): ScrapeBatchResult = coroutineScope {
    val requestedDescriptors = registry.filter(portals)
    val requestedIds = requestedDescriptors.map { it.id }
    val outcomes = requestedDescriptors.map { descriptor ->
      async {
        runDescriptorSafe(descriptor, query).also { outcome ->
          onPortalComplete(outcome.id, outcome.error)
        }
      }
    }.awaitAll()

    val succeeded = mutableListOf<SkillId.Search>()
    val failed = linkedMapOf<SkillId.Search, String>()
    val postings = mutableListOf<ScrapedPostingRecord>()
    val seenUrls = LinkedHashSet<String>()

    for (outcome in outcomes) {
      if (outcome.error != null) {
        failed[outcome.id] = outcome.error
      } else {
        succeeded.add(outcome.id)
        for (posting in outcome.postings) {
          val urlKey = posting.links.normalized.ifBlank {
            posting.links.canonicalApply.ifBlank { posting.links.source }
          }
          if (urlKey.isNotBlank() && seenUrls.add(urlKey)) {
            postings.add(posting)
          }
        }
      }
    }

    if (!portals.isNullOrEmpty()) {
      for (missing in portals) {
        if (registry.descriptor(missing) == null) {
          failed[missing] = "Portal '${missing.slug}' is not registered in backend registry."
        }
      }
    }

    ScrapeBatchResult(
      requested = if (portals.isNullOrEmpty()) {
        requestedIds
      } else {
        portals.toList()
      },
      succeeded = succeeded,
      failed = failed,
      postings = postings,
    )
  }

  /**
   * Fetches rich posting details for [target] and optional [postingId] from portal [id].
   *
   * @param id Strongly typed portal identifier.
   * @param target Company board slug or posting URL.
   * @param postingId Optional portal-native job identifier.
   * @return Canonical [PortalDetailResponseRecord].
   * @throws UnsupportedOperationException if [id] does not expose a detail provider.
   */
  public suspend fun detail(
    id: SkillId.Search,
    target: String,
    postingId: String? = null,
  ): PortalDetailResponseRecord {
    val descriptor = requireDescriptor(id)
    val provider = descriptor.detailProvider
      ?: throw UnsupportedOperationException("Portal '${id.slug}' does not support detail lookups.")
    return provider(target, postingId)
  }

  /**
   * Executes Step 4.75 health probes concurrently for [ids] (or all registered portals).
   *
   * @param ids Optional subset of portals to probe.
   * @return List of [PortalHealthReportRecord] entries.
   */
  public suspend fun checkHealth(ids: Set<SkillId.Search>? = null): List<PortalHealthReportRecord> = coroutineScope {
    registry.filter(ids).map { descriptor ->
      async { PortalHealthEvaluator.evaluate(descriptor) }
    }.awaitAll()
  }

  /**
   * Returns self-describing [SkillDescriptorRecord] entries for all registered search portals.
   *
   * @return List of [SkillDescriptorRecord] metadata entries.
   */
  public fun skillDescriptors(): List<SkillDescriptorRecord> = registry.allDescriptors().map { descriptor ->
    val segment = descriptor.id.gradleModuleName
    val endpoints = buildList {
      add("/skills/search/$segment")
      if (descriptor.supportsDetail && descriptor.detailProvider != null) {
        add("/skills/search/$segment/detail")
      }
      add("/skills/search/$segment/health")
    }
    SkillDescriptorRecord(
      id = descriptor.id,
      description = descriptor.description,
      endpoints = endpoints,
    )
  }

  // Isolate unexpected provider failures so a broken portal cannot cancel the entire scrape batch.
  private suspend fun runDescriptorSafe(
    descriptor: PortalSkillDescriptor,
    query: PortalSearchQuery,
  ): PortalRunOutcome = try {
    val response = descriptor.searchProvider(query)
    PortalRunOutcome(id = descriptor.id, postings = response.results)
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (ioError: IOException) {
    PortalRunOutcome(id = descriptor.id, error = ioError.message ?: "Network IO error")
  } catch (httpError: ResponseException) {
    PortalRunOutcome(id = descriptor.id, error = "HTTP ${httpError.response.status.value}: ${httpError.message}")
  } catch (argError: IllegalArgumentException) {
    PortalRunOutcome(id = descriptor.id, error = argError.message ?: "Invalid query")
  } catch (stateError: IllegalStateException) {
    PortalRunOutcome(id = descriptor.id, error = stateError.message ?: "Portal state error")
  }

  private fun requireDescriptor(id: SkillId.Search): PortalSkillDescriptor = registry.descriptor(id)
    ?: throw IllegalArgumentException("Portal '${id.slug}' is not registered.")

  /** Per-portal search execution outcome capturing returned postings or an error message. */
  private data class PortalRunOutcome(
    /** Portal identifier whose search was executed. */
    internal val id: SkillId.Search,
    /** Raw postings returned when the portal query succeeded. */
    internal val postings: List<ScrapedPostingRecord> = emptyList(),
    /** Failure message when the portal query failed, or `null` on success. */
    internal val error: String? = null,
  )

  /**
   * Factory helpers for constructing [JobScraperService].
   */
  public companion object {
    /**
     * Creates a configured [JobScraperService] using [registry].
     *
     * @param registry Portal descriptor registry (defaults to [PortalSkillRegistry.defaultRegistry]).
     * @return Configured [JobScraperService].
     */
    public fun create(registry: PortalSkillRegistry = PortalSkillRegistry.defaultRegistry()): JobScraperService =
      JobScraperService(registry = registry)
  }
}
