package dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.model

import kotlinx.serialization.Serializable

/**
 * Aggregated workspace build report served by `:serveBuildReport` / `:collectBuildReports`.
 *
 * @property workspaceName Root Gradle workspace name.
 * @property projectCount Number of self-reported projects included in [projects].
 * @property projects List of individual project reports across included builds.
 */
@Serializable
public data class WorkspaceBuildReport(
  public val workspaceName: String,
  public val projectCount: Int = 0,
  public val projects: List<ProjectBuildReport> = emptyList(),
)

/**
 * Self-reported Gradle metadata for a single project.
 *
 * @property buildName Included build root name (e.g. `ai-job-tracker_frontend`).
 * @property path Gradle project path within its build (e.g. `:apps:android`).
 * @property name Project name.
 * @property group Project Maven group.
 * @property version Project version.
 * @property projectDir Relative path from the included build root.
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
  public val name: String,
  public val group: String = "",
  public val version: String = "",
  public val projectDir: String = "",
  public val plugins: List<String> = emptyList(),
  public val extensions: List<ReportedExtension> = emptyList(),
  public val dependencies: List<ReportedDependency> = emptyList(),
  public val tasks: List<ReportedTask> = emptyList(),
  public val properties: Map<String, String> = emptyMap(),
) {
  /**
   * Canonical identifier combining [buildName] and [path].
   */
  public val qualifiedId: String
    get() = "$buildName$path"
}

/**
 * A configured Gradle extension on a project.
 *
 * @property name Extension name (e.g. `kotlin`, `android`).
 * @property type Simple public type name of the extension.
 */
@Serializable
public data class ReportedExtension(public val name: String, public val type: String)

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

/**
 * A reverse (incoming) dependency edge showing which project depends on a target project.
 *
 * @property fromQualifiedId Qualified ID of the depending project.
 * @property configuration Configuration through which the dependency is declared.
 */
public data class IncomingDependency(public val fromQualifiedId: String, public val configuration: String)

/**
 * Analytical index over a [WorkspaceBuildReport], grouping projects by included build
 * and pre-computing reverse (incoming) dependency directions.
 *
 * @property report Underlying [WorkspaceBuildReport].
 */
public class BuildReportIndex(public val report: WorkspaceBuildReport) {
  /**
   * Projects grouped by [ProjectBuildReport.buildName], sorted alphabetically.
   */
  public val projectsByBuild: Map<String, List<ProjectBuildReport>> =
    report.projects
      .groupBy { it.buildName }
      .toSortedMap()
      .mapValues { (_, list) -> list.sortedBy { it.path } }

  /**
   * Flat ordered list of all projects across all included builds.
   */
  public val allProjects: List<ProjectBuildReport> =
    projectsByBuild.values.flatten()

  private val incomingByTarget: Map<String, List<IncomingDependency>> =
    buildMap<String, MutableList<IncomingDependency>> {
      for (project in allProjects) {
        for (dep in project.dependencies) {
          if (dep.kind == "project") {
            val targetKey = "${project.buildName}${dep.target}"
            getOrPut(targetKey) { mutableListOf() }
              .add(IncomingDependency(project.qualifiedId, dep.configuration))
          }
        }
      }
    }.mapValues { (_, list) -> list.distinct().sortedBy { it.fromQualifiedId } }

  /**
   * Returns all projects that declare a project dependency on [project].
   *
   * @param project Target project to inspect.
   * @return Sorted list of [IncomingDependency] edges pointing to [project].
   */
  public fun incomingDependenciesOf(project: ProjectBuildReport): List<IncomingDependency> =
    incomingByTarget[project.qualifiedId].orEmpty()

  /**
   * Filters [allProjects] by a case-insensitive substring match against build name, path, or group.
   *
   * @param query Search query; blank returns all projects.
   * @return Matching projects in deterministic order.
   */
  public fun filterProjects(query: String): List<ProjectBuildReport> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return allProjects
    return allProjects.filter { project ->
      project.buildName.contains(trimmed, ignoreCase = true) ||
        project.path.contains(trimmed, ignoreCase = true) ||
        project.group.contains(trimmed, ignoreCase = true)
    }
  }
}
