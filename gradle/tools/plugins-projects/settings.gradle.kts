@file:Suppress("UnstableApiUsage")

import org.gradle.api.initialization.resolve.RepositoriesMode

rootProject.name = "ai-job-tracker_gradle-tools_plugins-projects"

pluginManagement {
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
  includeBuild("../plugins-docs")
  includeBuild("../plugins-settings")
}

plugins {
  id("dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin") version "3.2.0"
  id("dev.fnc314.aijobtracker.gradletools.settings.vulnerabilities")
}

versionCatalogsBuilder {
  catalog("libs")
  catalog("local")
  catalog("tools")
  catalog("vulnerabilities")
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
}

buildCache {
  local {
    isEnabled = true
    isPush = true
    val isCi =
      System.getenv("CI").equals("true", ignoreCase = true) ||
        System.getenv("GITHUB_ACTIONS").equals("true", ignoreCase = true)
    if (!isCi) {
      directory = gradle.gradleUserHomeDir.resolve("build-cache/ai-job-tracker/${settingsDir.name}")
    }
  }
}