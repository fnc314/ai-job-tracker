package dev.fnc314.aijobtracker.gradle.plugins.config

import dev.fnc314.aijobtracker.gradle.catalog.CatalogTypes
import dev.fnc314.aijobtracker.gradle.plugins.BaseConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.commonMain
import dev.fnc314.aijobtracker.gradle.plugins.kotlinMultiplatform
import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Concern convention plugin providing Room 3 runtime and SQLite platform-specific driver bundles across all targets.
 */
public class DataSourceDependenciesConventionPlugin : Plugin<Project>, BaseConventionPlugin {
    override fun apply(target: Project): Unit {
        target.configurePlugin()
    }

    override fun Project.configurePlugin(): Unit {
        pluginManager.withPlugin(CatalogTypes.LibsPlugins.KOTLIN_MULTIPLATFORM(this).get().pluginId) {
            kotlinMultiplatform {
                commonMain {
                    dependencies {
                        implementation(CatalogTypes.LibsBundles.ROOM(project))
                    }
                }
                sourceSets.matching { it.name == "iosMain" }.configureEach { sourceSet ->
                    sourceSet.dependencies {
                        implementation(CatalogTypes.LibsBundles.SQLITE_BUNDLED(project))
                    }
                }
                sourceSets.matching { it.name == "jvmMain" }.configureEach { sourceSet ->
                    sourceSet.dependencies {
                        implementation(CatalogTypes.LibsBundles.SQLITE_BUNDLED(project))
                    }
                }
                dependencies.add("androidMainImplementation", CatalogTypes.LibsBundles.SQLITE_BUNDLED(this@configurePlugin))
                sourceSets.matching { it.name == "wasmJsMain" || it.name == "jsMain" }.configureEach { sourceSet ->
                    sourceSet.dependencies {
                        implementation(CatalogTypes.LibsBundles.SQLITE_WEB(project))
                    }
                }
            }
        }
    }
}
