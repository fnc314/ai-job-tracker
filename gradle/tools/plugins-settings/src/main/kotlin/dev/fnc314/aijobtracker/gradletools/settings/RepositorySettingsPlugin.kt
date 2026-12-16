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
        repos.addJsToolingRepos()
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
  maven { repo ->
    repo.url = java.net.URI.create("https://maven-central.storage-download.googleapis.com/maven2")
  }
  mavenCentral()
  gradlePluginPortal()
}

private fun RepositoryHandler.addJsToolingRepos() {
  ivy { repo ->
    repo.url = java.net.URI.create("https://nodejs.org/dist/")
    repo.patternLayout { layout ->
      layout.artifact("v[revision]/[artifact](-v[revision]-[classifier]).[ext]")
    }
    repo.metadataSources { sources ->
      sources.artifact()
    }
    repo.content { content ->
      content.includeModule("org.nodejs", "node")
    }
  }
  ivy { repo ->
    repo.url = java.net.URI.create("https://github.com/yarnpkg/yarn/releases/download/")
    repo.patternLayout { layout ->
      layout.artifact("v[revision]/[artifact](-v[revision]).[ext]")
    }
    repo.metadataSources { sources ->
      sources.artifact()
    }
    repo.content { content ->
      content.includeModule("com.yarnpkg", "yarn")
    }
  }
}
