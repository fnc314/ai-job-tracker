package dev.fnc314.aijobtracker.gradle.plugins.report

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.attributes.Attribute
import java.io.File

/**
 * Convention plugin allowing any Gradle project to self-report its coordinates,
 * properties, plugins, extensions, outgoing dependencies, and registered tasks
 * into a JSON artifact exposed via the `buildReportElements` outgoing configuration.
 */
public class ProjectBuildReportPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    val reportTask =
      target.tasks.register("reportProjectBuildInfo", ReportProjectBuildInfoTask::class.java) { task ->
        task.group = "reporting"
        task.description = "Self-reports this project's Gradle properties, plugins, extensions, dependencies, and tasks as JSON."
        task.outputFile.set(target.layout.buildDirectory.file("reports/build-info/project-report.json"))
        task.reportJson.set(target.provider { buildProjectJson(target) })
      }

    val reportElements =
      target.configurations.create(BUILD_REPORT_ELEMENTS_CONFIGURATION) { config ->
        config.isCanBeConsumed = true
        config.isCanBeResolved = false
        config.attributes.attribute(BUILD_REPORT_ATTRIBUTE, BUILD_REPORT_ATTRIBUTE_VALUE)
      }

    target.artifacts.add(reportElements.name, reportTask.flatMap { it.outputFile }) { artifact ->
      artifact.builtBy(reportTask)
    }
  }

  private fun buildProjectJson(project: Project): String {
    val buildName = project.gradle.rootProject.name
    val fullPath = if (project.path == ":") ":$buildName" else ":$buildName${project.path}"
    val projectDirRel =
      runCatching {
        project.projectDir.relativeTo(project.gradle.rootProject.projectDir).path.ifEmpty { "." }
      }.getOrDefault(project.projectDir.name)

    val plugins =
      project.plugins
        .map { it::class.java.name }
        .distinct()
        .sorted()

    val extensions =
      project.extensions.extensionsSchema.elements
        .map { it.name to it.publicType.simpleName }
        .sortedBy { it.first }

    val dependencies =
      project.configurations
        .flatMap { config ->
          config.dependencies.map { dep ->
            val kind = if (dep is ProjectDependency) "project" else "external"
            val targetPath =
              if (dep is ProjectDependency) {
                dep.path
              } else {
                listOfNotNull(dep.group, dep.name).joinToString(":")
              }
            ReportedDependency(
              configuration = config.name,
              kind = kind,
              group = dep.group.orEmpty(),
              name = dep.name,
              version = dep.version.orEmpty(),
              target = targetPath,
            )
          }
        }.distinct()
        .sortedWith(compareBy({ it.configuration }, { it.kind }, { it.target }))

    val tasks =
      project.tasks.names
        .sorted()
        .mapNotNull { taskName ->
          runCatching {
            val t = project.tasks.named(taskName).get()
            ReportedTask(
              name = t.name,
              group = t.group.orEmpty(),
              description = t.description.orEmpty(),
              type = t::class.java.simpleName.removeSuffix("_Decorated"),
            )
          }.getOrNull()
        }

    val properties =
      project.properties
        .filterKeys { key -> isSafePropertyKey(key) }
        .mapNotNull { (k, v) ->
          val text = if (k == "path") fullPath else v?.toString()?.take(160) ?: return@mapNotNull null
          if (text.contains('\n')) return@mapNotNull null
          k to text
        }.sortedBy { it.first }
        .take(40)

    return buildString {
      append("{\n")
      append("  \"buildName\": ${jsonString(buildName)},\n")
      append("  \"path\": ${jsonString(fullPath)},\n")
      append("  \"name\": ${jsonString(project.name)},\n")
      append("  \"group\": ${jsonString(project.group.toString())},\n")
      append("  \"version\": ${jsonString(project.version.toString())},\n")
      append("  \"projectDir\": ${jsonString(projectDirRel.replace(File.separatorChar, '/'))},\n")
      append("  \"plugins\": [${plugins.joinToString(", ") { jsonString(it) }}],\n")
      append("  \"extensions\": [")
      append(
        extensions.joinToString(", ") { (n, t) ->
          "{\"name\": ${jsonString(n)}, \"type\": ${jsonString(t)}}"
        },
      )
      append("],\n")
      append("  \"dependencies\": [")
      append(
        dependencies.joinToString(", ") { d ->
          "{\"configuration\": ${jsonString(d.configuration)}, \"kind\": ${jsonString(d.kind)}, " +
            "\"group\": ${jsonString(d.group)}, \"name\": ${jsonString(d.name)}, " +
            "\"version\": ${jsonString(d.version)}, \"target\": ${jsonString(d.target)}}"
        },
      )
      append("],\n")
      append("  \"tasks\": [")
      append(
        tasks.joinToString(", ") { t ->
          "{\"name\": ${jsonString(t.name)}, \"group\": ${jsonString(t.group)}, " +
            "\"description\": ${jsonString(t.description)}, \"type\": ${jsonString(t.type)}}"
        },
      )
      append("],\n")
      append("  \"properties\": {")
      append(properties.joinToString(", ") { (k, v) -> "${jsonString(k)}: ${jsonString(v)}" })
      append("}\n")
      append("}\n")
    }
  }

  private fun isSafePropertyKey(key: String): Boolean {
    val lower = key.lowercase()
    val sensitive = listOf("token", "secret", "password", "key", "auth", "credential", "signing")
    if (sensitive.any { lower.contains(it) }) return false
    return key in SAFE_PROPERTIES || key.startsWith("org.gradle.") || key.startsWith("kotlin.") || key.startsWith("android.")
  }

  private data class ReportedDependency(
    val configuration: String,
    val kind: String,
    val group: String,
    val name: String,
    val version: String,
    val target: String,
  )

  private data class ReportedTask(
    val name: String,
    val group: String,
    val description: String,
    val type: String,
  )

  /**
   * Shared constants for build-report outgoing/resolvable configurations.
   */
  public companion object {
    /** Outgoing consumable configuration name exposed by each reporting project. */
    public const val BUILD_REPORT_ELEMENTS_CONFIGURATION: String = "buildReportElements"

    /** Resolvable root configuration name used to collect project reports. */
    public const val BUILD_REPORT_CONFIGURATION: String = "buildReport"

    /** Custom Gradle attribute identifying build-report JSON artifacts. */
    public val BUILD_REPORT_ATTRIBUTE: Attribute<String> =
      Attribute.of("dev.fnc314.aijobtracker.build.report", String::class.java)

    /** Attribute value for JSON build-report artifacts. */
    public const val BUILD_REPORT_ATTRIBUTE_VALUE: String = "project-report-json"

    private val SAFE_PROPERTIES =
      setOf(
        "name",
        "group",
        "version",
        "path",
        "description",
        "defaultTasks",
        "status",
      )

    internal fun jsonString(raw: String): String {
      val escaped =
        buildString(raw.length + 2) {
          append('"')
          for (ch in raw) {
            when (ch) {
              '"' -> append("\\\"")
              '\\' -> append("\\\\")
              '\b' -> append("\\b")
              '\u000C' -> append("\\f")
              '\n' -> append("\\n")
              '\r' -> append("\\r")
              '\t' -> append("\\t")
              else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
            }
          }
          append('"')
        }
      return escaped
    }
  }
}
