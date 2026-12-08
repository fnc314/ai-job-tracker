package dev.fnc314.aijobtracker.gradle.plugins.config

import dev.fnc314.aijobtracker.gradle.catalog.CatalogTypes
import dev.fnc314.aijobtracker.gradle.plugins.BaseConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.functional.KotlinJvmConventionPlugin
import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Convention plugin for backend service modules.
 *
 * Delegates Kotlin/JVM, toolchain, explicit API, testing, Detekt, and Dokka setup to
 * [KotlinJvmConventionPlugin], then attaches shared Ktor server, Firebase Admin, coroutines,
 * datetime, and serialization dependencies.
 */
public class BackendServiceConventionPlugin : Plugin<Project>, BaseConventionPlugin {
  /**
   * Applies backend service conventions to the target Gradle [Project].
   *
   * @param target The Gradle [Project] being configured.
   */
  public override fun apply(target: Project): Unit {
    target.configurePlugin()
  }

  override fun Project.configurePlugin() {
    plugins.apply(KotlinJvmConventionPlugin::class.java)

    // Add common dependencies
    dependencies.add("implementation", CatalogTypes.LibsLibraries.KTOR_SERVER_CORE(project))
    dependencies.add("implementation", CatalogTypes.LibsLibraries.KTOR_SERVER_NETTY(project))
    dependencies.add("implementation", CatalogTypes.LibsLibraries.FIREBASE_ADMIN(project))
    dependencies.add("implementation", CatalogTypes.LibsLibraries.KOTLINX_COROUTINES_CORE(project))
    dependencies.add("implementation", CatalogTypes.LibsLibraries.KOTLINX_DATETIME(project))
    dependencies.add("implementation", CatalogTypes.LibsLibraries.KOTLINX_SERIALIZATION_JSON(project))
  }
}
