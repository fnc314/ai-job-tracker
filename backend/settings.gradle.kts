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
include(":skills:runtime")
include(":skills:search:core")
include(":skills:search:ashby")
include(":skills:search:freehire")
include(":skills:search:greenhouse")
include(":skills:search:hn-hiring")
include(":skills:search:icims")
include(":skills:search:lever")
include(":skills:search:linkedin")
include(":skills:search:remoteok")
include(":skills:search:smartrecruiters")
include(":skills:search:taleo")
include(":skills:search:workable")
include(":skills:search:workday")
includeBuild("../records")
