rootProject.name = "frontend"

pluginManagement {
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
  includeBuild("../gradle/tools/plugins-settings")
  includeBuild("../gradle/tools/build-viewer")
  includeBuild("../gradle/tools/plugins-projects")
  includeBuild("../gradle/tools/plugins-docs")
  plugins {
    id("com.android.settings") version ("9.5.3")
    id("dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin") version ("3.2.0")
    id("dev.fnc314.gradle.plugins.settings.project-collections-gradle-settings-plugin") version ("5.5.0")
  }
}

plugins {
  id("com.android.settings") version ("9.5.3")
  id("org.gradle.toolchains.foojay-resolver-convention") version ("1.0.0")
  id("dev.fnc314.gradle.plugins.settings.version-catalogs-builder-gradle-settings-plugin") version ("3.2.0")
  id("dev.fnc314.aijobtracker.gradletools.settings.repositories")
  id("dev.fnc314.aijobtracker.gradletools.settings.build-cache")
  id("dev.fnc314.aijobtracker.gradletools.settings.vulnerabilities")
  id("dev.fnc314.gradle.plugins.settings.project-collections-gradle-settings-plugin") version ("5.5.0")
}

android {
  compileSdk {
    version = release(version = 37)
  }
  targetSdk {
    version = release(version = 37)
  }
  minSdk {
    version = release(version = 24)
  }
  buildToolsVersion = "37.0.0"
  lint {
    abortOnError = true
    absolutePaths = true
    checkAllWarnings = true
    checkDependencies = true
    checkGeneratedSources = true
    checkReleaseBuilds = true
    checkTestSources = true
    explainIssues = true
    ignoreTestFixturesSources = false
    ignoreTestSources = false
    ignoreWarnings = false
    noLines = false
    printTextReport = true
    quiet = false
    showAll = true
    warningsAsErrors = true
    disable.clear()
    targetSdk {
      version = release(version = 37)
    }
    toolchain {
      languageVersion = JavaLanguageVersion.of(21)
    }
  }
}

versionCatalogsBuilder {
  catalog("libs")
  catalog("local")
  catalog("tools")
  catalog("vulnerabilities")
}

projectCollections {
  flattenMiddleProjects = false
  registerProjectCollection(topLevelDir = "apps")
  registerProjectCollection(topLevelDir = "browser-extensions")
  registerProjectCollection(topLevelDir = "core")
  "features" toDepthOf 2
}

include(
  ":apps:internal:terminal:roadmap",
  ":apps:internal:terminal:gradle-build-viewer",
)

includeBuild("../records")
includeBuild("../backend")