import org.gradle.api.initialization.resolve.RepositoriesMode

rootProject.name = "plugins-projects"

pluginManagement {
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
  includeBuild("../plugins-docs")
  includeBuild("../plugins-settings")
}

plugins {
  id("dev.fnc314.gradle.plugins.version-catalogs-builder.settings") version "4.1.0"
  id("dev.fnc314.aijobtracker.gradletools.settings.vulnerabilities")
}

versionCatalogsBuilder {
  catalog("libs")
  catalog("local")
  catalog("tools")
  catalog("vulnerabilities")
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
}
