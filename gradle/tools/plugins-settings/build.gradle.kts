import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation

plugins {
  alias(libs.plugins.kotlinJvm)
  alias(tools.plugins.docs.leaf)
  alias(tools.plugins.projects.build.report)
  `java-gradle-plugin`
}

group = "dev.fnc314.ai-job-tracker.gradle.tools"
version = local.versions.version.get()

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
  }
}

dependencies {
  gradleApi()
  // Published as runtime constraints so they also apply to the root settings classpath,
  // which resolves before VulnerabilityConstraintsSettingsPlugin can apply eachDependency rules.
  constraints {
    listOf(
      vulnerabilities.bundles.bouncycastle,
      vulnerabilities.bundles.jackson,
    ).forEach { bundle -> bundle.get().forEach { implementation(it) } }
    listOf(
      vulnerabilities.commons.lang3,
      vulnerabilities.guava,
      vulnerabilities.httpclient,
      vulnerabilities.jdom2,
      vulnerabilities.jose4j,
      vulnerabilities.opentelemetry.api,
    ).forEach { implementation(it) }
  }
}

gradlePlugin {
  plugins {
    create("settings-build-cache") {
      id =
        tools.plugins.settings.build.cache
          .map { it.pluginId }
          .get()
      description = "Settings convention plugin configuring the local Gradle build cache per settings directory"
      implementationClass = "dev.fnc314.aijobtracker.gradletools.settings.BuildCacheSettingsPlugin"
      displayName = "Build Cache Settings Convention"
    }
    create("settings-repositories") {
      id =
        tools.plugins.settings.repositories
          .map { it.pluginId }
          .get()
      description =
        "Settings convention plugin configuring default repositories, RepositoriesMode.PREFER_SETTINGS, and TYPESAFE_PROJECT_ACCESSORS"
      implementationClass = "dev.fnc314.aijobtracker.gradletools.settings.RepositorySettingsPlugin"
      displayName = "Repository Settings Convention"
    }
    create("settings-vulnerabilities") {
      id =
        tools.plugins.settings.vulnerabilities
          .map { it.pluginId }
          .get()
      description =
        "Settings convention plugin enforcing gradle/vulnerabilities.versions.toml constraints across buildscript and project classpaths"
      implementationClass = "dev.fnc314.aijobtracker.gradletools.settings.VulnerabilityConstraintsSettingsPlugin"
      displayName = "Vulnerability Constraints Settings Convention"
    }
  }
}