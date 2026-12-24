package dev.fnc314.gradle.plugins.buildviewer.model

import kotlinx.serialization.Serializable

/**
 * Aggregated workspace build report emitted by `:collectBuildReports`.
 *
 * @property workspaceName Root Gradle workspace name.
 * @property projectCount Number of self-reported projects included in [projects].
 * @property includedBuilds Official included builds discovered from `settings.gradle.kts`.
 * @property projects List of individual project reports across the workspace.
 */
@Serializable
public data class WorkspaceBuildReport(
  public val workspaceName: String,
  public val projectCount: Int = 0,
  public val includedBuilds: List<IncludedBuildInfo> = emptyList(),
  public val projects: List<ProjectBuildReport> = emptyList(),
)

/**
 * Official metadata for a Gradle `includeBuild(...)` participant.
 *
 * @property name Official Gradle build name (as exposed by `IncludedBuild.name`).
 * @property dir Physical directory path relative to the workspace root (home of `gradlew`).
 * @property officialPath Official root-invocable Gradle path prefix (e.g. `:plugins-projects`).
 */
@Serializable
public data class IncludedBuildInfo(
  public val name: String,
  public val dir: String,
  public val officialPath: String,
)

/**
 * Self-reported Gradle metadata for a single project.
 *
 * @property buildName Included build root name (e.g. `frontend`, `plugins-projects`).
 * @property path Official composite Gradle path invocable from workspace root (e.g. `:frontend:apps:android`).
 * @property localPath Gradle `project.path` relative to its own included build (e.g. `:apps:android` or `:`).
 * @property name Project name.
 * @property group Project Maven group.
 * @property version Project version.
 * @property projectDir Physical directory path relative to the workspace root (home of `gradlew`).
 * @property plugins Applied plugin class names.
 * @property extensions Configured Gradle extensions.
 * @property dependencies Declared outgoing dependencies.
 * @property tasks Registered Gradle tasks.
 * @property properties Safe non-secret Gradle project properties.
 */
@Serializable
public data class ProjectBuildReport(
  public val buildName: String,
  public val path: String,
  public val localPath: String = path,
  public val name: String,
  public val group: String = "",
  public val version: String = "",
  public val projectDir: String = "",
  public val plugins: List<String> = emptyList(),
  public val extensions: List<ReportedExtension> = emptyList(),
  public val dependencies: List<ReportedDependency> = emptyList(),
  public val tasks: List<ReportedTask> = emptyList(),
  public val properties: Map<String, String> = emptyMap(),
)

/**
 * A configured Gradle extension on a project.
 *
 * @property name Extension name (e.g. `kotlin`, `android`).
 * @property type Simple public type name of the extension.
 */
@Serializable
public data class ReportedExtension(
  public val name: String,
  public val type: String,
)

/**
 * A declared dependency on a Gradle configuration.
 *
 * @property configuration Configuration name (e.g. `implementation`, `testImplementation`).
 * @property kind Either `"project"` or `"external"`.
 * @property group Maven group coordinate.
 * @property name Artifact or project name.
 * @property version Declared version (may be empty for catalog/project deps).
 * @property target Canonical target (`:path` for project deps, `group:name` for external deps).
 */
@Serializable
public data class ReportedDependency(
  public val configuration: String,
  public val kind: String,
  public val group: String = "",
  public val name: String = "",
  public val version: String = "",
  public val target: String = "",
)

/**
 * A registered Gradle task on a project.
 *
 * @property name Task name.
 * @property group Task group (may be empty).
 * @property description Task description (may be empty).
 * @property type Simple task class name.
 */
@Serializable
public data class ReportedTask(
  public val name: String,
  public val group: String = "",
  public val description: String = "",
  public val type: String = "",
)
