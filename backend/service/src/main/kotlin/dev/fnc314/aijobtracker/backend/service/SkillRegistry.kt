package dev.fnc314.aijobtracker.backend.service

import dev.fnc314.aijobtracker.backend.scraping.JobScraperService
import dev.fnc314.aijobtracker.records.parser.SkillDescriptorRecord
import dev.fnc314.aijobtracker.records.parser.SkillId

/**
 * Type-safe backend catalog of registered deterministic and AI-backed skills keyed strictly by
 * [SkillId].
 *
 * Powers `GET /skills` self-discovery and provides the extension point for workflow skills
 * (`upskill`, `interview-prep`, `job-application-assistant`) without raw string keys.
 */
public class SkillRegistry(
  private val descriptors: Map<SkillId, SkillDescriptorRecord>,
) {
  /**
   * Returns all registered skill descriptors across search and workflow domains.
   *
   * @return Ordered list of [SkillDescriptorRecord] entries.
   */
  public fun descriptors(): List<SkillDescriptorRecord> = descriptors.values.toList()

  /**
   * Looks up a registered descriptor by strongly typed [id].
   *
   * @param id Typed skill identifier.
   * @return Matching [SkillDescriptorRecord], or `null` if unregistered.
   */
  public fun descriptor(id: SkillId): SkillDescriptorRecord? = descriptors[id]

  /**
   * Factory helpers constructing default [SkillRegistry] catalogs.
   */
  public companion object {
    /**
     * Creates a [SkillRegistry] populated from [scraperService] search portals plus offloaded
     * workflow descriptors.
     *
     * @param scraperService Active registry-driven portal scraper service.
     * @return Configured [SkillRegistry].
     */
    public fun create(scraperService: JobScraperService = JobScraperService.create()): SkillRegistry {
      val map = linkedMapOf<SkillId, SkillDescriptorRecord>()
      for (descriptor in scraperService.skillDescriptors()) {
        map[descriptor.id] = descriptor
      }
      map[SkillId.Workflow.JOB_SCRAPER] = SkillDescriptorRecord(
        id = SkillId.Workflow.JOB_SCRAPER,
        description = "Multi-portal scrape orchestrator with deduplication, quick-fit scoring, and Firestore caching",
        endpoints = listOf("/jobs/scrape", "/skills/scrape/run", "/scrape/sessions"),
      )
      return SkillRegistry(map)
    }
  }
}
