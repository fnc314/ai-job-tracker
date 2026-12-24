pluginManagement {
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
  plugins {
    id("dev.fnc314.gradle.plugins.settings.project-collections-gradle-settings-plugin") version "5.5.0"
    id("dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin") version "3.2.0"
  }
  includeBuild("gradle/tools/build-viewer")
  includeBuild("gradle/tools/plugins-projects")
  includeBuild("gradle/tools/plugins-docs")
  includeBuild("gradle/tools/plugins-settings")
}

plugins {
  id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
  id("dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin") version "3.2.0"
  id("dev.fnc314.aijobtracker.gradletools.settings.repositories")
  id("dev.fnc314.aijobtracker.gradletools.settings.build-cache")
  id("dev.fnc314.aijobtracker.gradletools.settings.vulnerabilities")
  id("dev.fnc314.gradle.plugins.build-viewer.settings")
}

versionCatalogsBuilder {
  catalog("libs")
  catalog("local")
  catalog("tools")
  catalog("vulnerabilities")
}

rootProject.name = "ai-job-tracker"

includeBuild("backend")
includeBuild("frontend")
includeBuild("gradle/tools/build-viewer")
includeBuild("gradle/tools/plugins-projects")
includeBuild("gradle/tools/plugins-docs")
includeBuild("gradle/tools/plugins-settings")
includeBuild("records")
includeBuild("tests")