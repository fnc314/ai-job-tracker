package dev.fnc314.aijobtracker.gradle.plugins.functional

import dev.fnc314.aijobtracker.gradle.catalog.CatalogTypes
import dev.fnc314.aijobtracker.gradle.plugins.BaseConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.config.DetektConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.config.ProjectCoordinatesConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.internal.TestingConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.kotlinApiAndLanguageVersion
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

/**
 * Functional convention plugin for standardizing Kotlin/JVM modules across all subsystems.
 *
 * Applies the Kotlin/JVM plugin, locks JVM toolchain and compiler target/API/language versions
 * from `libs.versions.toml`, aligns Java `sourceCompatibility` and `targetCompatibility`, enables
 * `explicitApi()` for non-generated library/service modules, and applies shared testing, Detekt,
 * and Dokka leaf conventions.
 */
public class KotlinJvmConventionPlugin :
  Plugin<Project>,
  BaseConventionPlugin {
  /**
   * Applies the Kotlin/JVM conventions to the target Gradle [Project].
   *
   * @param target The Gradle [Project] being configured.
   */
  public override fun apply(target: Project): Unit {
    target.configurePlugin()
  }

  override fun Project.configurePlugin() {
    plugins.apply(CatalogTypes.LibsPlugins.KOTLIN_JVM(this).get().pluginId)

    val jvmToolchainVersion = CatalogTypes.LibsVersions.JVM_TOOLCHAIN.asString(this)
    val jvmTargetVersion = CatalogTypes.LibsVersions.JVM_TARGET.asString(this)
    val javaVersion = JavaVersion.toVersion(jvmTargetVersion)
    val kotlinVersion = this.kotlinApiAndLanguageVersion

    extensions.configure(KotlinJvmProjectExtension::class.java) { kotlin ->
      kotlin.jvmToolchain(jvmToolchainVersion.toInt())
      if (name != "proto" && rootProject.name != "ai-job-tracker_tests") {
        kotlin.explicitApi()
      }
      kotlin.compilerOptions {
        jvmTarget.set(JvmTarget.fromTarget(jvmTargetVersion))
        apiVersion.set(kotlinVersion)
        languageVersion.set(kotlinVersion)
      }
    }

    extensions.configure(JavaPluginExtension::class.java) { java ->
      java.sourceCompatibility = javaVersion
      java.targetCompatibility = javaVersion
    }

    plugins.apply(TestingConventionPlugin::class.java)
    plugins.apply(DetektConventionPlugin::class.java)

    if (rootProject.name != "ai-job-tracker_tests") {
      plugins.apply(ProjectCoordinatesConventionPlugin::class.java)
      plugins.apply(CatalogTypes.ToolsPlugins.DOCS_LEAF(this).get().pluginId)
    }
  }
}
