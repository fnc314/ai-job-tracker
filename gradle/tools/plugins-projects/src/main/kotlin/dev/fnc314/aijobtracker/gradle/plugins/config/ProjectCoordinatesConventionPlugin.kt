package dev.fnc314.aijobtracker.gradle.plugins.config

import dev.fnc314.aijobtracker.gradle.plugins.BaseConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.report.ProjectBuildReportPlugin
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension

/**
 * Concern convention plugin that dynamically determines a project's `group` from its root
 * project and Gradle `path`, and sets its `version` from `gradle/local.versions.toml`.
 */
public class ProjectCoordinatesConventionPlugin : Plugin<Project>, BaseConventionPlugin {

  /**
   * Applies project coordinate conventions (`group` and `version`) to the target [Project].
   *
   * @param target The Gradle [Project] being configured.
   */
  public override fun apply(target: Project): Unit {
    target.configurePlugin()
  }

  override fun Project.configurePlugin() {
    val subprojectPath = path.removePrefix(":").replace(":", ".")
    group = when (rootProject.name) {
      "ai-job-tracker_frontend" ->
        if (subprojectPath.isEmpty()) "dev.fnc314.aijobtracker.frontend" else "dev.fnc314.aijobtracker.$subprojectPath"
      "ai-job-tracker_backend" -> when {
        path.startsWith(":job-post:") -> "dev.fnc314.aijobtracker.backend.job-post"
        path.startsWith(":skills:search:") -> "dev.fnc314.aijobtracker.backend.skills.search"
        path.startsWith(":skills:") -> "dev.fnc314.aijobtracker.backend.skills"
        else -> "dev.fnc314.aijobtracker.backend"
      }
      "ai-job-tracker_records" -> "dev.fnc314.aijobtracker.records"
      "ai-job-tracker_internal" -> "dev.fnc314.aijobtracker.internal"
      else ->
        if (subprojectPath.isEmpty()) "dev.fnc314.aijobtracker" else "dev.fnc314.aijobtracker.$subprojectPath"
    }

    val catalogs = extensions.findByType(VersionCatalogsExtension::class.java)
    catalogs?.find("local")?.ifPresent { localCatalog ->
      localCatalog.findVersion("version").ifPresent { localVersion ->
        version = localVersion.requiredVersion
      }
    }

    pluginManager.apply(ProjectBuildReportPlugin::class.java)
  }
}
