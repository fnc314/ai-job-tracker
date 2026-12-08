package dev.fnc314.aijobtracker.gradle.plugins.functional

import dev.fnc314.aijobtracker.gradle.catalog.CatalogTypes
import dev.fnc314.aijobtracker.gradle.plugins.BaseConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.config.DetektConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.config.ProjectCoordinatesConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.configureKotlinMultiplatformExtension
import dev.fnc314.aijobtracker.gradle.plugins.internal.TestingConventionPlugin
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Base functional convention plugin for all Kotlin Multiplatform modules in the workspace.
 *
 * Enforces explicit API mode with warning severity, aligns the JVM toolchain, configures
 * common compilation targets (JVM, JS, WasmJS, iOS), and applies shared linting ([DetektConventionPlugin]),
 * documentation, and testing conventions.
 */
public class KotlinMultiplatformConventionPlugin :
  Plugin<Project>,
  BaseConventionPlugin {
  override fun apply(target: Project) {
    target.configurePlugin()
  }

  override fun Project.configurePlugin() {
    plugins.apply(
      CatalogTypes.LibsPlugins
        .KOTLIN_MULTIPLATFORM(this)
        .get()
        .pluginId,
    )

    configureKotlinMultiplatformExtension()
    val kotlin = extensions.getByType(KotlinMultiplatformExtension::class.java)

    // 2. Standard multiplatform targets
    with(kotlin) {
      jvm {
        compilerOptions {
          jvmTarget.set(
            JvmTarget.fromTarget(
              CatalogTypes.LibsVersions.JVM_TOOLCHAIN.asString(this@configurePlugin),
            ),
          )
        }
      }
      js {
        browser()
      }
      @OptIn(ExperimentalWasmDsl::class)
      wasmJs {
        browser()
      }
      iosArm64()
      iosSimulatorArm64()
      compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
      }
      sourceSets.apply {
        commonMain.dependencies {
          implementation(
            CatalogTypes.LibsLibraries.KOTLINX_DATETIME(project),
          )
        }
      }
    }

    // 3. Testing conventions (dependencies, logging, test tasks)
    plugins.apply(TestingConventionPlugin::class.java)

    // 4. Dokka documentation conventions
    plugins.apply(CatalogTypes.ToolsPlugins.DOCS_LEAF(this).get().pluginId)

    // 5. Detekt static analysis and formatting conventions
    plugins.apply(DetektConventionPlugin::class.java)

    // 6. Project coordinates (group and version)
    plugins.apply(ProjectCoordinatesConventionPlugin::class.java)
  }
}
