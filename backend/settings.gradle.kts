pluginManagement {
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
  includeBuild("../gradle/tools/plugins-settings")
}

plugins {
  id("dev.fnc314.aijobtracker.gradletools.settings.subsystem")
}

rootProject.name = "ai-job-tracker_backend"

include(":service")
include(":job-post-ranking")
include(":job-post-scraping")
include(":artifact-compilation")
include(":tracker-conventions")
include(":email-classification")
include(":company-metadata-enrichment")
include(":event-chain")
include(":ai:client")
include(":oauth")
includeBuild("../records")
