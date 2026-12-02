package dev.fnc314.aijobtracker.gradletools.docs.catalog

import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependencyBundle
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.provider.Provider

/**
 * Type-safe bundle lookup contract scoped specifically to the 'local' VersionCatalog.
 */
public enum class LocalCatalogBundles(public val bundleKey: String) {
  RECORDS("records"),
  BACKEND("backend"),
  FRONTEND("frontend"),
  FRONTEND_APPS("frontend-apps"),
  FRONTEND_CORE("frontend-core"),
  FRONTEND_FEATURES("frontend-features"),
  INTERNAL("internal"),
  TOOLS("tools"),
  ;

  /**
   * Resolves the version catalog bundle provider from [project]'s `local` catalog.
   *
   * @param project Target Gradle project.
   * @return Lazy provider for the bundle's dependencies.
   */
  public fun find(project: Project): Provider<ExternalModuleDependencyBundle> =
    project.localCatalog.findBundle(bundleKey).orElseThrow {
      IllegalArgumentException("Missing bundle '$bundleKey' in local catalog")
    }

  /**
   * Registers this catalog bundle into the `dokka` configuration on [project].
   *
   * @param project Target Gradle project whose Dokka configuration consumes this bundle.
   */
  public fun applyToDocs(project: Project): Unit {
    project.dependencies.addProvider("dokka", find(project))
  }
}

/** Extension to retrieve the 'local' VersionCatalog */
internal val Project.localCatalog: VersionCatalog
  get() = extensions.getByType(VersionCatalogsExtension::class.java).named("local")
