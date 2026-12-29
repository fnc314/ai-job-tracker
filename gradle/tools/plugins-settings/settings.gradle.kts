import org.gradle.api.initialization.resolve.RepositoriesMode

rootProject.name = "plugins-settings"

pluginManagement {
  repositories {
    google()
    maven("https://maven-central.storage-download.googleapis.com/maven2")
    mavenCentral()
    gradlePluginPortal()
  }
  includeBuild("../plugins-docs")
}

plugins {
  id("dev.fnc314.gradle.plugins.version-catalogs-builder.settings") version "4.1.0"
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
    maven("https://maven-central.storage-download.googleapis.com/maven2")
    mavenCentral()
    gradlePluginPortal()
  }
}
