import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation
import java.time.Instant

plugins {
  alias(libs.plugins.kotlinJvm)
  alias(tools.plugins.docs.leaf)
  `java-gradle-plugin`
}

group = "dev.fnc314.ai-job-tracker.gradle.tools"
version = local.versions.version.get()

apply(from = "../build-report.gradle.kts")

kotlin {
  @OptIn(ExperimentalAbiValidation::class)
  abiValidation {
    referenceDumpDir = layout.projectDirectory.dir("api")
  }
  explicitApi()
  jvmToolchain(
    libs.versions.jvm.toolchain
      .get()
      .toInt(),
  )
  compilerOptions {
    apiVersion =
      libs.versions.kotlin.asProvider().map {
        KotlinVersion.fromVersion(it.substringBeforeLast("."))
      }
    languageVersion =
      libs.versions.kotlin.asProvider().map {
        KotlinVersion.fromVersion(it.substringBeforeLast("."))
      }
    optIn =
      setOf(
        "kotlin.time.ExperimentalTime",
        "kotlin.uuid.ExperimentalUuidApi",
        "kotlin.io.path.ExperimentalPathApi",
        "kotlin.contracts.ExperimentalContracts",
        "org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi",
        "kotlinx.coroutines.ExperimentalCoroutinesApi",
        "kotlinx.serialization.ExperimentalSerializationApi",
      )
  }
}

dependencies {
  gradleApi()
  implementation(libs.android.gradle.plugin)
  implementation(libs.bundles.serialization)
  implementation(libs.compose.gradle.plugin)
  implementation(libs.detekt.gradle.plugin)
  implementation(libs.dokka.gradle.plugin)
  implementation(libs.koin.compiler.gradle.plugin)
  implementation(libs.kotlin.gradle.plugin)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.ksp.gradle.plugin)

  constraints {
    vulnerabilities.run {
      bundles.bouncycastle.zip(bundles.jackson) { bc, j ->
        implementation(bc)
        implementation(j)
      }
    }
    implementation(vulnerabilities.commons.lang3)
    implementation(vulnerabilities.guava)
    implementation(vulnerabilities.httpclient)
    implementation(vulnerabilities.jdom2)
    implementation(vulnerabilities.jose4j)
    implementation(vulnerabilities.opentelemetry.api)
  }
}

gradlePlugin {
  plugins {
    create("multiplatform-library") {
      id =
        tools.plugins.projects.multiplatform.library
          .map { it.pluginId }
          .get()
      description = "Applies Android Kotlin Multiplatform Library Plugin"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.MultiplatformLibrary"
      displayName = "Multiplatform Library"
    }
    create("kotlin-multiplatform") {
      id =
        tools.plugins.projects.kotlin.multiplatform
          .map { it.pluginId }
          .get()
      description = "Applies Kotlin Multiplatform toolchains and target conventions"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.functional.KotlinMultiplatformConventionPlugin"
      displayName = "Kotlin Multiplatform Convention"
    }
    create("android-application") {
      id =
        tools.plugins.projects.android.application
          .map { it.pluginId }
          .get()
      description = "Applies Android Application plugin and SDK conventions"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.functional.AndroidApplicationConventionPlugin"
      displayName = "Android KMP Library Convention"
    }
    create("android-kmp-library") {
      id =
        tools.plugins.projects.android.kmp.library
          .map { it.pluginId }
          .get()
      description = "Applies Android KMP Library toolchain and SDK conventions"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.functional.AndroidKmpLibraryConventionPlugin"
      displayName = "Android KMP Library Convention"
    }
    create("compose") {
      id =
        tools.plugins.projects.compose
          .map { it.pluginId }
          .get()
      description = "Applies Compose Multiplatform and Compose Compiler plugins"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.functional.ComposeConventionPlugin"
      displayName = "Compose Multiplatform Convention"
    }
    create("dependencies-compose") {
      id =
        tools.plugins.projects.dependencies.compose
          .map { it.pluginId }
          .get()
      description = "Applies Compose UI and tooling dependency bundles"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.config.ComposeDependenciesConventionPlugin"
      displayName = "Compose Dependencies Convention"
    }
    create("dependencies-firebase") {
      id =
        tools.plugins.projects.dependencies.firebase
          .map { it.pluginId }
          .get()
      description = "Configures Firebase dependencies"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.config.RemoteDependenciesConventionPlugin"
      displayName = "Firebase Dependencies Convention"
    }
    create("dependencies-serialization") {
      id =
        tools.plugins.projects.dependencies.serialization
          .map { it.pluginId }
          .get()
      description = "Applies Kotlin Serialization plugin and runtime library"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.config.SerializationDependenciesConventionPlugin"
      displayName = "Serialization Dependencies Convention"
    }
    create("dependencies-di") {
      id =
        tools.plugins.projects.dependencies.di
          .map { it.pluginId }
          .get()
      description = "Applies DI dependency bundles"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.config.KoinDependenciesConventionPlugin"
      displayName = "DI Dependencies Convention"
    }
    create("dependencies-koin") {
      id =
        tools.plugins.projects.dependencies.koin
          .map { it.pluginId }
          .get()
      description = "Applies DI dependency bundles (legacy alias)"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.config.KoinDependenciesConventionPlugin"
      displayName = "Koin Dependencies Convention"
    }
    create("dependencies-navigation") {
      id =
        tools.plugins.projects.dependencies.navigation
          .map { it.pluginId }
          .get()
      description = "Applies Compose Navigation and Serialization dependencies"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.config.NavigationDependenciesConventionPlugin"
      displayName = "Navigation Dependencies Convention"
    }
    create("dependencies-datasource") {
      id =
        tools.plugins.projects.dependencies.datasource
          .map { it.pluginId }
          .get()
      description = "Applies Room and SQLite data source dependency bundles across targets"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.config.DataSourceDependenciesConventionPlugin"
      displayName = "Data Source Dependencies Convention"
    }
    create("kotlin-jvm") {
      id =
        tools.plugins.projects.kotlin.jvm
          .map { it.pluginId }
          .get()
      description = "Applies Kotlin/JVM toolchain, explicit API, Detekt, testing, and Dokka conventions"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.functional.KotlinJvmConventionPlugin"
      displayName = "Kotlin JVM Convention"
    }
    create("detekt") {
      id =
        tools.plugins.projects.detekt
          .asProvider()
          .map { it.pluginId }
          .get()
      description = "Applies Detekt static analysis and formatting conventions"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.config.DetektConventionPlugin"
      displayName = "Detekt Static Analysis Convention"
    }
    create("detekt-aggregate") {
      id =
        tools.plugins.projects.detekt.aggregate
          .map { it.pluginId }
          .get()
      description = "Registers an aggregate detekt task across subsystem modules"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.config.DetektAggregateConventionPlugin"
      displayName = "Detekt Aggregate Convention"
    }
    create("backend-service") {
      id =
        tools.plugins.projects.backend.service
          .map { it.pluginId }
          .get()
      description = "Applies backend service conventions (Ktor, Firebase, Kotlin/JVM)"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.config.BackendServiceConventionPlugin"
      displayName = "Backend Service Convention"
    }
    create("skill-tool") {
      id =
        tools.plugins.projects.skill.tool
          .map { it.pluginId }
          .get()
      description = "Applies Kotlin/JVM skill CLI conventions and cacheable skillJar fat-JAR packaging"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.functional.SkillToolConventionPlugin"
      displayName = "Skill Tool Convention"
    }
    create("browser-extension") {
      id =
        tools.plugins.projects.browser.extension
          .map { it.pluginId }
          .get()
      description = "Applies cross-browser MV3 extension manifest generation, packaging, and storefront publish tasks"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.functional.BrowserExtensionConventionPlugin"
      displayName = "Browser Extension Convention"
    }
    create("project-coordinates") {
      id =
        tools.plugins.projects.coordinates
          .map { it.pluginId }
          .get()
      description = "Dynamically determines project group from project path and version from local.versions.toml"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.config.ProjectCoordinatesConventionPlugin"
      displayName = "Project Coordinates Convention"
    }
    create("build-report") {
      id =
        tools.plugins.projects.build.report
          .asProvider()
          .map { it.pluginId }
          .get()
      description = "Self-reports project Gradle properties, plugins, extensions, dependencies, and tasks as JSON"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.report.ProjectBuildReportPlugin"
      displayName = "Project Build Report"
    }
    create("build-report-root") {
      id =
        tools.plugins.projects.build.report.root
          .map { it.pluginId }
          .get()
      description = "Collects project build reports across included builds, serves them over loopback HTTP, and launches gradle-build-viewer"
      implementationClass = "dev.fnc314.aijobtracker.gradle.plugins.report.RootBuildReportPlugin"
      displayName = "Root Build Report"
    }
  }
}