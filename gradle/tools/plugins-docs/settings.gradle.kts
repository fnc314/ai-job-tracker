@file:Suppress("UnstableApiUsage")

import org.gradle.api.initialization.resolve.RepositoriesMode

rootProject.name = "ai-job-tracker_gradle-tools_plugins-docs"

pluginManagement {
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
}

plugins {
  id("dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin") version "3.1.3"
}

versionCatalogsBuilder {
  catalog("libs")
  catalog("local")
  catalog("tools")
  catalog("vulnerabilities")
  catalog("docsLibs", "gradle/tools/plugins-docs/gradle/docsLibs.versions.toml")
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
    directory = gradle.gradleUserHomeDir.resolve("build-cache/ai-job-tracker/ai-job-tracker")
  }
}

