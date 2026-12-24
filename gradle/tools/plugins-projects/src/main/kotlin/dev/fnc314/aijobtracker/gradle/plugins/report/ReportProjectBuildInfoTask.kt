package dev.fnc314.aijobtracker.gradle.plugins.report

import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Gradle task that writes a self-reported JSON snapshot of a single project's
 * coordinates, properties, applied plugins, extensions, dependencies, and tasks.
 *
 * All metadata is captured into [reportJson] during configuration so execution
 * remains fully compatible with Gradle Configuration Cache and Isolated Projects.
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
    target.parentFile.mkdirs()
    target.writeText(reportJson.get())
  }
}
