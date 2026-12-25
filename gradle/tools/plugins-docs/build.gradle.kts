import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation

plugins {
  alias(libs.plugins.kotlinJvm)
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
  compileOnly(gradleApi())
  api(libs.dokka.gradle.plugin)
  compileOnly(libs.bundles.dokka)

  constraints {
    vulnerabilities.bundles.jackson
      .get()
      .forEach { implementation(it) }
  }
}

gradlePlugin {
  plugins {
    create("docs-root") {
      id =
        tools.plugins.docs.root
          .map { it.pluginId }
          .get()
      description = "Dokka Root Convention Plugin - Configures aggregated repository-wide documentation"
      implementationClass = "dev.fnc314.aijobtracker.gradletools.docs.RootDocsConventionPlugin"
      displayName = "Docs Root Convention"
    }
    create("docs-node") {
      id =
        tools.plugins.docs.node
          .map { it.pluginId }
          .get()
      description = "Dokka Node Convention Plugin - Aggregates child leaf and node documentation bundles"
      implementationClass = "dev.fnc314.aijobtracker.gradletools.docs.NodeDocsConventionPlugin"
      displayName = "Docs Node Convention"
    }
    create("docs-leaf") {
      id =
        tools.plugins.docs.leaf
          .map { it.pluginId }
          .get()
      description = "Dokka Leaf Convention Plugin - Generates documentation and binds API links for leaf projects"
      implementationClass = "dev.fnc314.aijobtracker.gradletools.docs.LeafDocsConventionPlugin"
      displayName = "Docs Leaf Convention"
    }
  }
}