pluginManagement {
  includeBuild("../gradle/tools/plugins-settings")
  includeBuild("../gradle/tools/build-viewer")
  includeBuild("../gradle/tools/plugins-projects")
  includeBuild("../gradle/tools/plugins-docs")
  plugins {
    id("dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin") version "3.2.0"
  }
}

plugins {
  id("dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin") version "3.2.0"
  id("dev.fnc314.aijobtracker.gradletools.settings.repositories")
  id("dev.fnc314.aijobtracker.gradletools.settings.build-cache")
  id("dev.fnc314.aijobtracker.gradletools.settings.vulnerabilities")
}

versionCatalogsBuilder {
  catalog("libs")
  catalog("local")
  catalog("tools")
  catalog("vulnerabilities")
}

rootProject.name = "records"

include(":conventions")
include(":proto")
include(":parser")