package dev.fnc314.aijobtracker.gradle.plugins.functional

import java.io.Serializable

/**
 * Type-safe skill identifier used by [SkillToolExtension] in Gradle build scripts.
 *
 * Mirrors [dev.fnc314.aijobtracker.records.parser.SkillId] inside the Gradle build-logic layer
 * so module build scripts never depend on raw unvalidated string identifiers or create a
 * circular included-build dependency on `records`.
 */
public sealed interface SkillToolId : Serializable {
  /**
   * Canonical kebab-case skill identifier used in output JAR names (e.g. `"ashby-search"`).
   */
  public val slug: String

  /**
   * Skill category domain (`"search"` or `"workflow"`).
   */
  public val domain: String

  /**
   * Leaf Gradle directory name under `backend/skills/<domain>/`.
   */
  public val gradleModuleName: String

  /**
   * Supported job-portal search skill identifiers.
   *
   * @property slug Canonical skill slug.
   * @property gradleModuleName Leaf directory name under `backend/skills/search/`.
   */
  public enum class Search(
    public override val slug: String,
    public override val gradleModuleName: String = slug.removeSuffix("-search"),
  ) : SkillToolId {
    ASHBY("ashby-search"),
    FREEHIRE("freehire-search"),
    GREENHOUSE("greenhouse-search"),
    HN_HIRING("hn-hiring-search"),
    ICIMS("icims-search"),
    LEVER("lever-search"),
    LINKEDIN("linkedin-search"),
    REMOTEOK("remoteok-search"),
    SMARTRECRUITERS("smartrecruiters-search"),
    TALEO("taleo-search"),
    WORKABLE("workable-search"),
    WORKDAY("workday-search"),
    ;

    /**
     * Domain identifier for portal search skills.
     */
    public override val domain: String
      get() = "search"
  }

  /**
   * Supported workflow and orchestration skill identifiers.
   *
   * @property slug Canonical skill slug.
   * @property gradleModuleName Leaf directory name under `backend/skills/workflow/`.
   */
  public enum class Workflow(
    public override val slug: String,
    public override val gradleModuleName: String = slug,
  ) : SkillToolId {
    JOB_SCRAPER("job-scraper"),
    UPSKILL("upskill"),
    APPLICATION_ASSISTANT("job-application-assistant"),
    INTERVIEW_PREP("interview-prep"),
    ;

    /**
     * Domain identifier for workflow skills.
     */
    public override val domain: String
      get() = "workflow"
  }

  /**
   * Lookup utilities for resolving default [SkillToolId] values from Gradle project paths.
   */
  public companion object {
    /**
     * Complete list of all [SkillToolId] entries across search and workflow domains.
     */
    public val entries: List<SkillToolId> = Search.entries + Workflow.entries

    /**
     * Resolves a Gradle project path such as `":skills:search:ashby"` to its matching [SkillToolId].
     *
     * @param gradlePath Project path reported by Gradle.
     * @return Matching [SkillToolId], or `null` if the path does not correspond to a known skill.
     */
    public fun fromGradlePath(gradlePath: String): SkillToolId? {
      val segments = gradlePath.trim(':').split(':')
      val moduleName = segments.lastOrNull()?.takeIf { it.isNotBlank() } ?: return null
      val domainHint = segments.getOrNull(segments.size - 2)
      return when (domainHint) {
        "search" -> Search.entries.firstOrNull { it.gradleModuleName == moduleName || it.slug == moduleName }
        "workflow" -> Workflow.entries.firstOrNull { it.gradleModuleName == moduleName || it.slug == moduleName }
        else -> entries.firstOrNull { it.gradleModuleName == moduleName || it.slug == moduleName }
      }
    }
  }
}
