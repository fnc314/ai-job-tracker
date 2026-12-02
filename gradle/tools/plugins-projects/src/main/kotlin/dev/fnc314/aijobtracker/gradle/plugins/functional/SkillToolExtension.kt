package dev.fnc314.aijobtracker.gradle.plugins.functional

import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input

/**
 * DSL extension registered on projects applying [SkillToolConventionPlugin] (`skillTool { ... }`).
 */
public abstract class SkillToolExtension {
  /**
   * Strongly typed skill identifier controlling the output fat-JAR filename (`<slug>-skill.jar`).
   */
  @get:Input
  public abstract val id: Property<SkillToolId>
}
