package dev.fnc314.aijobtracker.gradle.plugins.report

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Aggregates per-project `project-report.json` files from the root and included
 * builds into a single `workspace-report.json` consumed by the local HTTP server
 * and `internal/apps/terminal/gradle-build-viewer`.
 */
@DisableCachingByDefault(because = "Aggregates live workspace build reports into a single JSON file")
public abstract class CollectBuildReportsTask : DefaultTask() {
  /**
   * Workspace root project name.
   */
  @get:Input
  public abstract val workspaceName: Property<String>

  /**
   * Per-project JSON report files resolved from `buildReport`.
   */
  @get:InputFiles
  @get:PathSensitive(PathSensitivity.RELATIVE)
  public abstract val projectReportFiles: ConfigurableFileCollection

  /**
   * Aggregated workspace JSON output file.
   */
  @get:OutputFile
  public abstract val outputFile: RegularFileProperty

  /**
   * Merges all resolved project JSON reports into [outputFile].
   */
  @TaskAction
  public fun collectReports() {
    val files = projectReportFiles.files.filter { it.isFile }.sortedBy { it.absolutePath }
    val payloads = files.map { it.readText().trim() }.filter { it.isNotEmpty() }

    val merged =
      buildString {
        append("{\n")
        append("  \"workspaceName\": ${ProjectBuildReportPlugin.jsonString(workspaceName.get())},\n")
        append("  \"projectCount\": ${payloads.size},\n")
        append("  \"projects\": [\n")
        append(payloads.joinToString(",\n"))
        append("\n  ]\n")
        append("}\n")
      }

    val target = outputFile.get().asFile
    target.parentFile.mkdirs()
    target.writeText(merged)
    logger.lifecycle("Collected ${payloads.size} project build reports into ${target.absolutePath}")
  }
}
