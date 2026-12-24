package dev.fnc314.aijobtracker.gradle.plugins.config

import dev.fnc314.aijobtracker.gradle.plugins.BaseConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.report.ProjectBuildReportPlugin
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension

/**
 * Concern convention plugin that dynamically determines a project's canonical Maven `group`
 * (`dev.fnc314.ai-job-tracker[.<subsystem>][.<parent-path-segments>]`) without repeating the
 * artifact name, sets its `version` from `gradle/local.versions.toml`, and applies
 * [ProjectBuildReportPlugin].
 */
public class ProjectCoordinatesConventionPlugin : Plugin<Project>, BaseConventionPlugin {

  /**
   * Applies canonical project coordinate conventions (`group` and `version`) to the target [Project].
   *
   * @param target The Gradle [Project] being configured.
   */
  public override fun apply(target: Project): Unit {
    target.configurePlugin()
  }

  override fun Project.configurePlugin() {
    val subsystem = rootProject.name.removePrefix("ai-job-tracker_")
    val segments = path.split(':').filter { it.isNotEmpty() }
    val parentSegments = segments.dropLast(1)

    group =
      if (segments.isEmpty()) {
        ROOT_GROUP
      } else {
        (listOf(ROOT_GROUP, subsystem) + parentSegments).joinToString(".")
      }

    val catalogs = extensions.findByType(VersionCatalogsExtension::class.java)
    catalogs?.find("local")?.ifPresent { localCatalog ->
      localCatalog.findVersion("version").ifPresent { localVersion ->
        version = localVersion.requiredVersion
      }
    }

    pluginManager.apply(ProjectBuildReportPlugin::class.java)
  }

  private companion object {
    private const val ROOT_GROUP: String = "dev.fnc314.ai-job-tracker"
  }
}
