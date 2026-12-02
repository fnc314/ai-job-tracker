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

rootProject.name = "ai-job-tracker_internal"

include(":apps-terminal-roadmap")
project(":apps-terminal-roadmap").projectDir = file("apps/terminal/roadmap")
