pluginManagement {
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
  plugins {
    id("dev.fnc314.gradle.plugins.project-collections.settings") version "6.2.0"
    id("dev.fnc314.gradle.plugins.version-catalogs-builder.settings") version "4.1.0"
  }
  includeBuild("gradle/tools/plugins-projects")
  includeBuild("gradle/tools/plugins-docs")
  includeBuild("gradle/tools/plugins-settings")
}

plugins {
  id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
  id("dev.fnc314.gradle.plugins.version-catalogs-builder.settings") version "4.1.0"
  id("dev.fnc314.aijobtracker.gradletools.settings.repositories")
  id("dev.fnc314.aijobtracker.gradletools.settings.build-cache")
  id("dev.fnc314.aijobtracker.gradletools.settings.vulnerabilities")
  id("dev.fnc314.gradle.plugins.build-viewer.settings") version "3.3.0"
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
includeBuild("gradle/tools/plugins-projects")
includeBuild("gradle/tools/plugins-docs")
includeBuild("gradle/tools/plugins-settings")
includeBuild("records")
includeBuild("tests")