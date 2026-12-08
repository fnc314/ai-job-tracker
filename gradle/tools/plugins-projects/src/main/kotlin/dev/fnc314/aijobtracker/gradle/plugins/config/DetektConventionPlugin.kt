package dev.fnc314.aijobtracker.gradle.plugins.config

import dev.detekt.gradle.extensions.DetektExtension
import dev.fnc314.aijobtracker.gradle.catalog.CatalogTypes
import dev.fnc314.aijobtracker.gradle.plugins.BaseConventionPlugin
import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Applies and configures Detekt 2.x static analysis and formatting conventions for a [Project].
 *
 * Resolves shared Detekt YAML configuration files from `config/detekt/detekt-*.yml`, configures
 * source globbing across all `src/<sourceSet>/kotlin` directories, and attaches ktlint wrapper and
 * Compose Detekt rule dependencies.
 */
public class DetektConventionPlugin : Plugin<Project>, BaseConventionPlugin {
  override fun apply(target: Project): Unit {
    target.configurePlugin()
  }

  override fun Project.configurePlugin(): Unit {
    pluginManager.apply(CatalogTypes.LibsPlugins.DETEKT(this).get().pluginId)

    extensions.configure(DetektExtension::class.java) { detekt ->
      val configDir = rootProject.file("../../config/detekt").takeIf { it.exists() }
        ?: rootProject.file("../config/detekt").takeIf { it.exists() }
        ?: rootProject.file("config/detekt")

      detekt.toolVersion.set(CatalogTypes.LibsVersions.DETEKT.asString(this))
      detekt.source.setFrom(
        fileTree("src").include("*/kotlin/**/*.kt", "*/kotlin/**/*.kts"),
      )
      detekt.config.setFrom(
        fileTree(configDir).include("detekt-*.yml"),
      )
      detekt.buildUponDefaultConfig.set(false)
      detekt.allRules.set(false)
      detekt.parallel.set(true)
      detekt.autoCorrect.set(
        providers.gradleProperty("detekt.autoCorrect").map(String::toBoolean).orElse(false),
      )
    }

    dependencies.add(
      "detektPlugins",
      CatalogTypes.LibsLibraries.DETEKT_RULES_KTLINT_WRAPPER(this).get(),
    )
    dependencies.add(
      "detektPlugins",
      CatalogTypes.LibsLibraries.COMPOSE_RULES_DETEKT(this).get(),
    )
  }
}
