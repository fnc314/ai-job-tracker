@file:Suppress("UnstableApiUsage")

package dev.fnc314.aijobtracker.gradletools.settings

import dev.fnc314.gradle.plugins.settings.versioncatalogsbuildergradlesettingsplugin.VersionCatalogsBuilderGradleSettingsPlugin
import dev.fnc314.gradle.plugins.settings.versioncatalogsbuildergradlesettingsplugin.versionCatalogsBuilder
import org.gradle.api.Plugin
import org.gradle.api.initialization.Settings
import org.gradle.api.initialization.resolve.RepositoriesMode
import java.io.File

/**
 * Settings convention plugin for workspace subsystem builds (`backend`, `records`, `frontend`,
 * `internal`, `tests`).
 *
 * Delegates workspace root discovery and shared version catalog registration (`libs`, `local`,
 * `tools`) to [VersionCatalogsBuilderGradleSettingsPlugin], enables `TYPESAFE_PROJECT_ACCESSORS`,
 * locks shared plugin/dependency repositories with [RepositoriesMode.PREFER_SETTINGS], configures
 * the shared local Gradle build cache under `GRADLE_USER_HOME/build-caches`, and includes shared
 * tool builds (`plugins-projects`, `plugins-docs`).
 */
public class SubsystemSettingsPlugin : Plugin<Settings> {
  /**
   * Applies subsystem settings conventions to the target Gradle [Settings] instance.
   *
   * @param settings The Gradle [Settings] instance being configured.
   */
  public override fun apply(settings: Settings): Unit {
    settings.plugins.apply(VersionCatalogsBuilderGradleSettingsPlugin::class.java)
    val catalogsBuilder = settings.versionCatalogsBuilder
    catalogsBuilder.catalog("libs")
    catalogsBuilder.catalog("local")
    catalogsBuilder.catalog("tools")

    val extension = settings.extensions.create(
      "subsystemSettings",
      SubsystemSettingsExtension::class.java,
    )
    extension.projectRoot.convention(catalogsBuilder.projectRoot)

    settings.enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

    settings.pluginManagement.repositories { handler ->
      handler.google()
      handler.mavenCentral()
      handler.gradlePluginPortal()
    }

    settings.dependencyResolutionManagement { management ->
      management.repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
      management.repositories { handler ->
        handler.google()
        handler.mavenCentral()
        handler.gradlePluginPortal()
      }
    }

    settings.buildCache { cache ->
      cache.local { localCache ->
        localCache.isEnabled = true
        localCache.isPush = true
        localCache.directory = settings.gradle.gradleUserHomeDir.resolve("build-caches")
      }
    }

    settings.gradle.settingsEvaluated {
      val rootDir = catalogsBuilder.projectRoot.get().asFile

      val toolsToInclude = if (extension.toolBuildsList.isNotEmpty()) {
        extension.toolBuildsList
      } else {
        listOf(
          "gradle/tools/plugins-projects",
          "gradle/tools/plugins-docs",
        )
      }

      for (relPath in toolsToInclude) {
        val buildDir = File(rootDir, relPath)
        if (buildDir.exists()) {
          settings.pluginManagement.includeBuild(buildDir.absolutePath)
        }
      }
    }
  }
}
