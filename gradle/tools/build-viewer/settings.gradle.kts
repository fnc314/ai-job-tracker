pluginManagement {
  repositories {
    gradlePluginPortal()
    mavenCentral()
  }
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
  repositories {
    mavenCentral()
  }
}

rootProject.name = "gradle-build-viewer"

include(":model")
include(":plugin-settings")
include(":plugin-project")
