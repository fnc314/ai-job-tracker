package dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.model

import kotlinx.serialization.Serializable

/**
 * Official metadata for a Gradle `includeBuild(...)` participant.
 *
 * @property name Official Gradle build name.
 * @property dir Physical directory path relative to the workspace root.
 * @property officialPath Official root-invocable Gradle path prefix.
 */
@Serializable
public data class IncludedBuildInfo(
  public val name: String,
  public val dir: String,
  public val officialPath: String,
)

/**
 * Aggregated workspace build report served by `:serveBuildReport` / `:collectBuildReports`.
 *
 * @property workspaceName Root Gradle workspace name.
 * @property projectCount Number of self-reported projects included in [projects].
 * @property includedBuilds Official included builds discovered from `settings.gradle.kts`.
 * @property projects List of individual project reports across included builds.
 */
@Serializable
public data class WorkspaceBuildReport(
  public val workspaceName: String,
  public val projectCount: Int = 0,
  public val includedBuilds: List<IncludedBuildInfo> = emptyList(),
  public val projects: List<ProjectBuildReport> = emptyList(),
)

/**
 * Self-reported Gradle metadata for a single project.
 *
 * @property buildName Included build root name (e.g. `frontend`).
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
) {
  /**
   * Canonical composite Gradle path combining [buildName] and [path] (e.g. `:frontend:apps:android`).
   */
  public val qualifiedId: String
    get() =
      when {
        path == ":$buildName" || path.startsWith(":$buildName:") -> path
        path == ":" -> ":$buildName"
        else -> ":$buildName$path"
      }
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
 * @property rootScope Optional workspace-relative root directory to narrow visible projects.
 */
public class BuildReportIndex(
  public val report: WorkspaceBuildReport,
  public val rootScope: String = "",
) {
  /**
   * Normalized workspace-relative root scope (`""` means repository root).
   */
  public val normalizedRoot: String = rootScope.trim().trim('/').let { if (it == ".") "" else it }

  private val includedBuildsByName: Map<String, IncludedBuildInfo> =
    report.includedBuilds.associateBy { it.name }

  private val scopedProjects: List<ProjectBuildReport> =
    if (normalizedRoot.isEmpty()) {
      report.projects
    } else {
      report.projects.filter { project ->
        val dir = project.projectDir.trim('/')
        dir == normalizedRoot || dir.startsWith("$normalizedRoot/")
      }
    }

  /**
   * Projects grouped by [ProjectBuildReport.buildName], sorted alphabetically.
   */
  public val projectsByBuild: Map<String, List<ProjectBuildReport>> =
    scopedProjects
      .groupBy { it.buildName }
      .toSortedMap()
      .mapValues { (_, list) -> list.sortedBy { it.path } }

  /**
   * Flat ordered list of all projects across all included builds within [normalizedRoot].
   */
  public val allProjects: List<ProjectBuildReport> =
    projectsByBuild.values.flatten()

  /**
   * Returns [project]'s directory relative to [normalizedRoot] (or workspace root if unscoped).
   *
   * @param project Target project.
   * @return Relative directory path.
   */
  public fun relativeDirOf(project: ProjectBuildReport): String {
    val dir = project.projectDir.trim('/')
    if (normalizedRoot.isEmpty()) return dir.ifEmpty { "." }
    if (dir == normalizedRoot) return "."
    return dir.removePrefix("$normalizedRoot/").ifEmpty { "." }
  }

  /**
   * Returns the official [IncludedBuildInfo] for [project]'s build, if available.
   *
   * @param project Target project.
   * @return Matching [IncludedBuildInfo] or `null`.
   */
  public fun includedBuildOf(project: ProjectBuildReport): IncludedBuildInfo? =
    includedBuildsByName[project.buildName]

  private val incomingByTarget: Map<String, List<IncomingDependency>> =
    buildMap<String, MutableList<IncomingDependency>> {
      for (project in allProjects) {
        for (dep in project.dependencies) {
          if (dep.kind == "project") {
            val targetKey =
              if (dep.target == ":${project.buildName}" || dep.target.startsWith(":${project.buildName}:")) {
                dep.target
              } else {
                ":${project.buildName}${dep.target}"
              }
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

  /**
   * Builds a flattened list of visible [TreeRow] items for a Finder/IntelliJ-style collapsible tree.
   *
   * @param query Optional substring filter; when non-blank, matching branches auto-expand.
   * @param expandedIds Set of currently expanded folder node IDs.
   * @return Ordered list of visible [TreeRow] entries.
   */
  public fun buildVisibleTree(query: String, expandedIds: Set<String>): List<TreeRow> {
    val filtered = filterProjects(query)
    val autoExpand = query.isNotBlank()
    val root = MutableTreeNode(id = "", label = "", parentId = null)

    for (project in filtered) {
      val buildLabel = project.buildName
      val buildNode = root.child(id = buildLabel, label = buildLabel, parentId = null)
      val relativePath = project.qualifiedId.removePrefix(":$buildLabel")
      val segments = relativePath.split(':').filter { it.isNotEmpty() }
      var current = buildNode
      for ((idx, segment) in segments.withIndex()) {
        val nextId = "${current.id}:$segment"
        val next = current.child(id = nextId, label = segment, parentId = current.id)
        if (idx == segments.lastIndex) {
          next.project = project
        }
        current = next
      }
      if (segments.isEmpty()) {
        buildNode.project = project
      }
    }

    val rows = mutableListOf<TreeRow>()
    fun walk(node: MutableTreeNode, depth: Int) {
      val hasChildren = node.children.isNotEmpty()
      val isExpanded = hasChildren && (autoExpand || node.id in expandedIds)
      rows +=
        TreeRow(
          id = node.id,
          parentId = node.parentId,
          label = node.label,
          depth = depth,
          hasChildren = hasChildren,
          isExpanded = isExpanded,
          project = node.project,
          descendantProjectCount = node.countProjects(),
        )
      if (isExpanded) {
        for (child in node.children.values.sortedBy { it.label }) {
          walk(child, depth + 1)
        }
      }
    }
    for (buildNode in root.children.values.sortedBy { it.label }) {
      walk(buildNode, 0)
    }
    return rows
  }
}

/**
 * A single visible row in the collapsible Finder/IntelliJ-style project tree.
 *
 * @property id Unique hierarchical node ID.
 * @property parentId Parent node ID, or `null` for top-level included builds.
 * @property label Short display name for this path segment.
 * @property depth Indentation depth (`0` for included builds).
 * @property hasChildren Whether this node has nested child segments.
 * @property isExpanded Whether children are currently visible.
 * @property project Associated [ProjectBuildReport] if this node is a Gradle project.
 * @property descendantProjectCount Total number of Gradle projects under this node.
 */
public data class TreeRow(
  public val id: String,
  public val parentId: String?,
  public val label: String,
  public val depth: Int,
  public val hasChildren: Boolean,
  public val isExpanded: Boolean,
  public val project: ProjectBuildReport?,
  public val descendantProjectCount: Int,
)

private class MutableTreeNode(
  val id: String,
  val label: String,
  val parentId: String?,
  var project: ProjectBuildReport? = null,
  val children: MutableMap<String, MutableTreeNode> = linkedMapOf(),
) {
  fun child(
    id: String,
    label: String,
    parentId: String?,
  ): MutableTreeNode = children.getOrPut(id) { MutableTreeNode(id, label, parentId) }

  fun countProjects(): Int = (if (project != null) 1 else 0) + children.values.sumOf { it.countProjects() }
}
