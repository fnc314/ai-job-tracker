package dev.fnc314.aijobtracker.gradle.plugins.config

import dev.fnc314.aijobtracker.gradle.catalog.CatalogTypes
import dev.fnc314.aijobtracker.gradle.plugins.BaseConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.config.kotlin.KotlinConfigConventionPlugin
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Concern convention plugin providing shared Compose UI, foundation, and tooling dependency bundles.
 */
public class ComposeDependenciesConventionPlugin : Plugin<Project>, BaseConventionPlugin {

    override fun apply(target: Project) {
        target.configurePlugin()
    }

    override fun Project.configurePlugin() {
        if (plugins.hasPlugin(CatalogTypes.LibsPlugins.KOTLIN_MULTIPLATFORM(this).get().pluginId)) {
            pluginManager.apply(KotlinConfigConventionPlugin.ComposeUI::class.java)
        }

        // Compose 1.13's empty JetBrains desktop bridge jars collide with AndroidX implementation jars.
        configurations.configureEach { config ->
            config.exclude(mapOf("group" to "org.jetbrains.compose.runtime", "module" to "runtime-desktop"))
            config.exclude(mapOf("group" to "org.jetbrains.compose.runtime", "module" to "runtime-saveable-desktop"))
        }
    }
}
