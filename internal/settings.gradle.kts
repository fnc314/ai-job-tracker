pluginManagement {
  includeBuild("../gradle/tools/plugins-settings")
  includeBuild("../gradle/tools/plugins-projects")
  includeBuild("../gradle/tools/plugins-docs")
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

rootProject.name = "ai-job-tracker_internal"

include(":apps-terminal-roadmap")
project(":apps-terminal-roadmap").projectDir = file("apps/terminal/roadmap")

include(":apps-terminal-gradle-build-viewer")
project(":apps-terminal-gradle-build-viewer").projectDir = file("apps/terminal/gradle-build-viewer")
