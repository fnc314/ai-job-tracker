pluginManagement {
  includeBuild("../gradle/tools/plugins-settings")
  includeBuild("../gradle/tools/build-viewer")
  includeBuild("../gradle/tools/plugins-projects")
  includeBuild("../gradle/tools/plugins-docs")
  plugins {
    id("dev.fnc314.gradle.plugins.settings.project-collections-gradle-settings-plugin") version "5.5.0"
    id("dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin") version "3.2.0"
  }
}

plugins {
  id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
  id("dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin") version "3.2.0"
  id("dev.fnc314.aijobtracker.gradletools.settings.repositories")
  id("dev.fnc314.aijobtracker.gradletools.settings.build-cache")
  id("dev.fnc314.aijobtracker.gradletools.settings.vulnerabilities")
  id("dev.fnc314.gradle.plugins.settings.project-collections-gradle-settings-plugin") version "5.5.0"
}

versionCatalogsBuilder {
  catalog("libs")
  catalog("local")
  catalog("tools")
  catalog("vulnerabilities")
}

rootProject.name = "backend"

include(":service")
include(":job-post:ranking")
include(":job-post:scraping")
include(":artifact-compilation")
include(":tracker-conventions")
include(":email-classification")
include(":company-metadata-enrichment")
include(":event-chain")
include(":oauth")

projectCollections {
  flattenMiddleProjects = false
  registerProjectCollection(topLevelDir = "ai")
  registerProjectCollection(topLevelDir = "skills")
  "skills" toDepthOf 2
}

includeBuild("../records")