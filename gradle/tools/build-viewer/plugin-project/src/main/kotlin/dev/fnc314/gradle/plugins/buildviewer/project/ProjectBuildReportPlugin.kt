package dev.fnc314.gradle.plugins.buildviewer.project

import dev.fnc314.gradle.plugins.buildviewer.model.ProjectBuildReport
import dev.fnc314.gradle.plugins.buildviewer.model.ReportedDependency
import dev.fnc314.gradle.plugins.buildviewer.model.ReportedExtension
import dev.fnc314.gradle.plugins.buildviewer.model.ReportedTask
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.attributes.Attribute
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File

/**
 * Gradle task that writes a self-reported JSON snapshot of a single project's
 * coordinates, properties, applied plugins, extensions, dependencies, and tasks.
 */
@DisableCachingByDefault(because = "Captures live project configuration metadata as JSON")
public abstract class ReportProjectBuildInfoTask : DefaultTask() {
  /**
   * Serialized JSON payload representing the project's evaluated Gradle model.
   */
  @get:Input
  public abstract val reportJson: Property<String>

  /**
   * Destination JSON file (defaults to `build/reports/build-info/project-report.json`).
   */
  @get:OutputFile
  public abstract val outputFile: RegularFileProperty

  /**
   * Writes [reportJson] to [outputFile].
   */
  @TaskAction
  public fun writeReport() {
    val target = outputFile.get().asFile
    target.parentFile?.mkdirs()
    target.writeText(reportJson.get())
  }
}

/**
 * Consumer-agnostic convention plugin allowing any Gradle project to self-report its
 * coordinates, official composite path, local path, workspace-relative directory,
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
        task.reportJson.set(target.provider { JSON.encodeToString(buildProjectReport(target)) })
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

  private fun buildProjectReport(project: Project): ProjectBuildReport {
    val buildName = project.gradle.rootProject.name
    val localPath = project.path
    val fullPath = if (localPath == ":") ":$buildName" else ":$buildName$localPath"
    val workspaceRootDir = resolveWorkspaceRootDir(project)
    val projectDirRel =
      runCatching {
        project.projectDir.relativeTo(workspaceRootDir).path.replace(File.separatorChar, '/').ifEmpty { "." }
      }.getOrDefault(project.projectDir.name)

    val plugins =
      project.plugins
        .map { it::class.java.name }
        .distinct()
        .sorted()

    val extensions =
      project.extensions.extensionsSchema.elements
        .map { ReportedExtension(name = it.name, type = it.publicType.simpleName) }
        .sortedBy { it.name }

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
        }.sortedBy { it.first.lowercase() }
        .take(40)
        .toMap()

    return ProjectBuildReport(
      buildName = buildName,
      path = fullPath,
      localPath = localPath,
      name = project.name,
      group = project.group.toString(),
      version = project.version.toString(),
      projectDir = projectDirRel,
      plugins = plugins,
      extensions = extensions,
      dependencies = dependencies,
      tasks = tasks,
      properties = properties,
    )
  }

  private fun resolveWorkspaceRootDir(project: Project): File {
    var current = project.gradle
    while (current.parent != null) {
      current = current.parent!!
    }
    return current.rootProject.projectDir
  }

  private fun isSafePropertyKey(key: String): Boolean {
    val lower = key.lowercase()
    val sensitive = listOf("token", "secret", "password", "key", "auth", "credential", "signing")
    if (sensitive.any { lower.contains(it) }) return false
    return key in SAFE_PROPERTIES || key.startsWith("org.gradle.") || key.startsWith("kotlin.") || key.startsWith("android.")
  }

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

    private val JSON: Json = Json { prettyPrint = true }
  }
}
