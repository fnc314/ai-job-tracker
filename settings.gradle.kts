@file:Suppress("UnstableApiUsage")

import org.gradle.api.initialization.resolve.RepositoriesMode

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
  includeBuild("gradle/tools/plugins-projects")
  includeBuild("gradle/tools/plugins-docs")
  includeBuild("gradle/tools/plugins-settings")
}

plugins {
  id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
  id("dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin") version "3.1.3"
}

versionCatalogsBuilder {
  catalog("libs")
  catalog("local")
  catalog("tools")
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
    directory = gradle.gradleUserHomeDir.resolve("build-caches")
  }
}

rootProject.name = "ai-job-tracker"

includeBuild("backend")
includeBuild("frontend")
includeBuild("gradle/tools/plugins-projects")
includeBuild("gradle/tools/plugins-docs")
includeBuild("gradle/tools/plugins-settings")
includeBuild("internal")
includeBuild("records")
includeBuild("tests")
