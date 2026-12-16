package dev.fnc314.aijobtracker.gradle.plugins.functional

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import dev.fnc314.aijobtracker.gradle.catalog.CatalogTypes
import dev.fnc314.aijobtracker.gradle.plugins.BaseConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.configure
import dev.fnc314.aijobtracker.gradle.plugins.configureKotlinMultiplatformExtension
import dev.fnc314.aijobtracker.gradle.plugins.internal.TestingConventionPlugin
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

/**
 * Functional convention plugin configuring Android target support within a Kotlin Multiplatform library module.
 *
 * Configures `compileSdk` and `minSdk` versions from the version catalog, computes package namespaces
 * from directory structure if omitted, and applies Android unit testing harnesses.
 */
public class AndroidKmpLibraryConventionPlugin :
  Plugin<Project>,
  BaseConventionPlugin {
  override fun apply(target: Project) {
    target.configurePlugin()
  }

  override fun Project.configurePlugin() {
    plugins.apply(
      CatalogTypes.LibsPlugins
        .ANDROID_MULTIPLATFORM_LIBRARY(this)
        .get()
        .pluginId,
    )

    configureKotlinMultiplatformExtension()

    val kotlin = extensions.getByType(KotlinMultiplatformExtension::class.java)

    val extAware = kotlin as ExtensionAware
    extAware.extensions.configure(KotlinMultiplatformAndroidLibraryTarget::class.java) { android ->
      android.buildToolsVersion = CatalogTypes.LibsVersions.ANDROID_BUILD_TOOLS.asString(project)
      android.compileSdk = CatalogTypes.LibsVersions.ANDROID_COMPILE_SDK.asInt(project)
      android.minSdk = CatalogTypes.LibsVersions.ANDROID_MIN_SDK.asInt(project)
      if (android.namespace == null) {
        val relative = projectDir.relativeTo(rootDir).invariantSeparatorsPath
        val sanitized =
          relative.split('/').joinToString(".") { segment ->
            segment.replace("-", "").lowercase()
          }
        android.namespace = "dev.fnc314.aijobtracker.$sanitized"
      }
      android.androidResources {
        enable = true
        failOnMissingConfigEntry = true
        resourcePrefix = "${project.name}_"
      }
      context(this) {
        android.lint.configure()
      }
    }

    val jvmTargetVersion =
      JvmTarget.fromTarget(
        CatalogTypes.LibsVersions.JVM_TARGET.asString(this),
      )
    tasks.withType(KotlinJvmCompile::class.java).configureEach { task ->
      task.compilerOptions.jvmTarget.set(jvmTargetVersion)
    }

    plugins.apply(TestingConventionPlugin::class.java)
  }
}