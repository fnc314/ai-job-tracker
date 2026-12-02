package dev.fnc314.aijobtracker.backend.scraping

import dev.fnc314.aijobtracker.backend.skills.search.ashby.AshbySearchSkill
import dev.fnc314.aijobtracker.backend.skills.search.core.PortalSkillDescriptor
import dev.fnc314.aijobtracker.backend.skills.search.freehire.FreeHireSearchSkill
import dev.fnc314.aijobtracker.backend.skills.search.greenhouse.GreenhouseSearchSkill
import dev.fnc314.aijobtracker.backend.skills.search.hnhiring.HnHiringSearchSkill
import dev.fnc314.aijobtracker.backend.skills.search.icims.IcimsSearchSkill
import dev.fnc314.aijobtracker.backend.skills.search.lever.LeverSearchSkill
import dev.fnc314.aijobtracker.backend.skills.search.linkedin.LinkedinSearchSkill
import dev.fnc314.aijobtracker.backend.skills.search.remoteok.RemoteOkSearchSkill
import dev.fnc314.aijobtracker.backend.skills.search.smartrecruiters.SmartRecruitersSearchSkill
import dev.fnc314.aijobtracker.backend.skills.search.taleo.TaleoSearchSkill
import dev.fnc314.aijobtracker.backend.skills.search.workable.WorkableSearchSkill
import dev.fnc314.aijobtracker.backend.skills.search.workday.WorkdaySearchSkill
import dev.fnc314.aijobtracker.records.parser.SkillId

/**
 * Type-safe registry of portal search skill descriptors keyed strictly by [SkillId.Search].
 *
 * Bridges local skill modules and in-process `@backend` scraping orchestration with zero raw
 * string configuration keys.
 */
public class PortalSkillRegistry(
  private val descriptors: Map<SkillId.Search, PortalSkillDescriptor>,
) {
  /**
   * Returns the registered descriptor for [id], or `null` if not currently registered.
   *
   * @param id Strongly typed portal search identifier.
   * @return Matching [PortalSkillDescriptor], or `null`.
   */
  public fun descriptor(id: SkillId.Search): PortalSkillDescriptor? = descriptors[id]

  /**
   * Returns all registered descriptors in stable enum order.
   *
   * @return Ordered list of [PortalSkillDescriptor] instances.
   */
  public fun allDescriptors(): List<PortalSkillDescriptor> = descriptors.values.toList()

  /**
   * Returns the set of [SkillId.Search] identifiers currently registered.
   *
   * @return Set of registered [SkillId.Search] keys.
   */
  public fun registeredIds(): Set<SkillId.Search> = descriptors.keys

  /**
   * Filters registered descriptors to [ids], or returns all descriptors when [ids] is null or empty.
   *
   * @param ids Optional subset of [SkillId.Search] identifiers to execute.
   * @return Filtered list of [PortalSkillDescriptor] entries.
   */
  public fun filter(ids: Set<SkillId.Search>?): List<PortalSkillDescriptor> =
    if (ids.isNullOrEmpty()) {
      allDescriptors()
    } else {
      ids.mapNotNull { descriptors[it] }
    }

  /**
   * Factory methods for building default and custom [PortalSkillRegistry] instances.
   */
  public companion object {
    /**
     * Builds the default registry backed by all 12 first-class Kotlin portal search skills.
     *
     * @return Configured [PortalSkillRegistry].
     */
    public fun defaultRegistry(): PortalSkillRegistry {
      val map = linkedMapOf<SkillId.Search, PortalSkillDescriptor>(
        SkillId.Search.ASHBY to AshbySearchSkill.descriptor,
        SkillId.Search.FREEHIRE to FreeHireSearchSkill.descriptor,
        SkillId.Search.GREENHOUSE to GreenhouseSearchSkill.descriptor,
        SkillId.Search.HN_HIRING to HnHiringSearchSkill.descriptor,
        SkillId.Search.ICIMS to IcimsSearchSkill.descriptor,
        SkillId.Search.LEVER to LeverSearchSkill.descriptor,
        SkillId.Search.LINKEDIN to LinkedinSearchSkill.descriptor,
        SkillId.Search.REMOTEOK to RemoteOkSearchSkill.descriptor,
        SkillId.Search.SMARTRECRUITERS to SmartRecruitersSearchSkill.descriptor,
        SkillId.Search.TALEO to TaleoSearchSkill.descriptor,
        SkillId.Search.WORKABLE to WorkableSearchSkill.descriptor,
        SkillId.Search.WORKDAY to WorkdaySearchSkill.descriptor,
      )
      return PortalSkillRegistry(map)
    }
  }
}
