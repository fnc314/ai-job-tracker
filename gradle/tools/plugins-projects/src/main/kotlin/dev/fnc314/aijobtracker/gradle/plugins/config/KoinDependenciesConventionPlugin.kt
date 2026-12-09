package dev.fnc314.aijobtracker.gradle.plugins.config

import dev.fnc314.aijobtracker.gradle.catalog.CatalogTypes
import dev.fnc314.aijobtracker.gradle.plugins.BaseConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.commonMain
import dev.fnc314.aijobtracker.gradle.plugins.kotlinMultiplatform
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.koin.compiler.plugin.KoinGradleExtension

/**
 * Concern convention plugin providing Koin core, Compose multiplatform, and Compiler Plugin setup.
 */
public class KoinDependenciesConventionPlugin :
  Plugin<Project>,
  BaseConventionPlugin {
  override fun apply(target: Project) {
    target.configurePlugin()
  }

  override fun Project.configurePlugin() {
    plugins.apply(CatalogTypes.LibsPlugins.KOIN_COMPILER(this).get().pluginId)
    extensions.configure(KoinGradleExtension::class.java) { ext ->
      ext.compileSafety.set(true)
    }

    kotlinMultiplatform {
      commonMain {
        dependencies {
          implementation(CatalogTypes.LibsBundles.KOIN(project))
          implementation(CatalogTypes.LibsBundles.KOIN_COMPILER(project))
        }
      }
    }
  }
}