@file:Suppress("UnstableApiUsage")

package dev.fnc314.aijobtracker.gradletools.settings

import org.gradle.api.Plugin
import org.gradle.api.artifacts.dsl.RepositoryHandler
import org.gradle.api.initialization.Settings
import org.gradle.api.initialization.resolve.RepositoriesMode

/**
 * Settings convention plugin configuring default repositories, [RepositoriesMode.PREFER_SETTINGS],
 * and the `TYPESAFE_PROJECT_ACCESSORS` feature preview.
 */
public class RepositorySettingsPlugin : Plugin<Settings> {

  /** Applies repository configuration and `TYPESAFE_PROJECT_ACCESSORS` to [target]. */
  override fun apply(target: Settings) {
    target.enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

    target.pluginManagement { pm ->
      pm.repositories { repos ->
        repos.addDefaultRepos()
      }
    }

    target.dependencyResolutionManagement { drm ->
      drm.repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
      drm.repositories { repos ->
        repos.addDefaultRepos()
      }
    }
  }
}

private fun RepositoryHandler.addDefaultRepos() {
  google { repo ->
    repo.mavenContent { content ->
      content.includeGroupAndSubgroups("androidx")
      content.includeGroupAndSubgroups("com.android")
      content.includeGroupAndSubgroups("com.google")
    }
  }
  mavenCentral()
  gradlePluginPortal()
}
