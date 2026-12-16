@file:Suppress("UnstableApiUsage")

import org.gradle.api.initialization.resolve.RepositoriesMode

rootProject.name = "ai-job-tracker_gradle-tools_plugins-settings"

pluginManagement {
  repositories {
    google()
    maven("https://maven-central.storage-download.googleapis.com/maven2")
    mavenCentral()
    gradlePluginPortal()
  }
  includeBuild("../plugins-docs")
}

plugins {
  id("dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin") version "3.1.3"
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
    maven("https://maven-central.storage-download.googleapis.com/maven2")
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