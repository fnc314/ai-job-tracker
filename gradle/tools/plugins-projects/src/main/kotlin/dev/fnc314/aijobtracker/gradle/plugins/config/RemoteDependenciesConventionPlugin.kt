package dev.fnc314.aijobtracker.gradle.plugins.config

import dev.fnc314.aijobtracker.gradle.catalog.CatalogTypes
import dev.fnc314.aijobtracker.gradle.plugins.BaseConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.hasAndroidPlugin
import dev.fnc314.aijobtracker.gradle.plugins.hasKotlinPlugin
import dev.fnc314.aijobtracker.gradle.plugins.kotlinMultiplatform
import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Convention plugin configuring Firebase dependencies, Google Play Services, and platform-specific BOMs.
 */
public class RemoteDependenciesConventionPlugin :
  BaseConventionPlugin,
  Plugin<Project> {
  /**
   * Applies Firebase dependencies to the target Gradle [Project].
   *
   * @param target The Gradle project being configured.
   */
  public override fun apply(target: Project): Unit {
    target.configurePlugin()
  }

  override fun Project.configurePlugin() {
    if (
      plugins.hasPlugin(
        CatalogTypes.LibsPlugins
          .ANDROID_APPLICATION(this)
          .get()
          .pluginId,
      )
    ) {
      plugins.apply(
        CatalogTypes.LibsPlugins
          .GOOGLE_PLAY_SERVICES(this)
          .get()
          .pluginId,
      )
    }

    if (hasKotlinPlugin) {
      dependencies.add(
        "androidMainImplementation",
        dependencies.platform(CatalogTypes.LibsLibraries.FIREBASE_BOM(this).get()),
      )
      CatalogTypes.LibsBundles.FIREBASE_ANDROID(this).get().forEach {
        dependencies.add("androidMainImplementation", it)
      }
      kotlinMultiplatform {
        sourceSets.jvmMain.dependencies {
          CatalogTypes.LibsBundles.FIREBASE_JVM(this@configurePlugin).get().forEach {
            implementation(it)
          }
        }
      }
    } else if (hasAndroidPlugin) {
      dependencies.add(
        "implementation",
        dependencies.platform(CatalogTypes.LibsLibraries.FIREBASE_BOM(this).get()),
      )
      CatalogTypes.LibsBundles.FIREBASE_ANDROID(this).get().forEach {
        dependencies.add("implementation", it)
      }
    } else {
      dependencies.add(
        "implementation",
        dependencies.platform(CatalogTypes.LibsLibraries.FIREBASE_BOM(this).get()),
      )
      CatalogTypes.LibsBundles.FIREBASE_JVM(this).get().forEach {
        dependencies.add("implementation", it)
      }
    }
  }
}
