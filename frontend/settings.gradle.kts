rootProject.name = "frontend"

pluginManagement {
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
  includeBuild("../gradle/tools/plugins-settings")
  includeBuild("../gradle/tools/plugins-projects")
  includeBuild("../gradle/tools/plugins-docs")
  plugins {
    id("com.android.settings") version ("9.5.3")
    id("dev.fnc314.gradle.plugins.version-catalogs-builder.settings") version ("4.0.1")
    id("dev.fnc314.gradle.plugins.project-collections.settings") version ("6.0.1")
  }
}

plugins {
  id("com.android.settings") version ("9.5.3")
  id("org.gradle.toolchains.foojay-resolver-convention") version ("1.0.0")
  id("dev.fnc314.gradle.plugins.version-catalogs-builder.settings") version ("4.0.1")
  id("dev.fnc314.aijobtracker.gradletools.settings.repositories")
  id("dev.fnc314.aijobtracker.gradletools.settings.build-cache")
  id("dev.fnc314.aijobtracker.gradletools.settings.vulnerabilities")
  id("dev.fnc314.gradle.plugins.project-collections.settings") version ("6.0.1")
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
)

includeBuild("../records")
includeBuild("../backend")