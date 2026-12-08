package dev.fnc314.aijobtracker.gradle.plugins.config

import dev.fnc314.aijobtracker.gradle.catalog.CatalogTypes
import dev.fnc314.aijobtracker.gradle.plugins.BaseConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.commonMain
import dev.fnc314.aijobtracker.gradle.plugins.kotlinMultiplatform
import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Concern convention plugin providing Koin core and Compose multiplatform dependency injection bundles.
 */
public class KoinDependenciesConventionPlugin :
  Plugin<Project>,
  BaseConventionPlugin {
  override fun apply(target: Project) {
    target.configurePlugin()
  }

  override fun Project.configurePlugin() {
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