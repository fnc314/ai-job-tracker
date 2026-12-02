package dev.fnc314.aijobtracker.gradletools.settings

import org.gradle.api.Action
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.model.ObjectFactory
import javax.inject.Inject

/**
 * Settings extension configuring workspace root discovery, version catalogs, and shared tool
 * builds for [SubsystemSettingsPlugin].
 *
 * @param objects Gradle [ObjectFactory] used to instantiate managed properties.
 */
public open class SubsystemSettingsExtension @Inject constructor(
  objects: ObjectFactory,
) {
  /**
   * Root directory of the repository/workspace.
   *
   * Defaults to auto-discovery via [dev.fnc314.gradle.plugins.settings.versioncatalogsbuildergradlesettingsplugin.VersionCatalogsBuilderGradleSettingsPlugin].
   */
  public val projectRoot: DirectoryProperty = objects.directoryProperty()

  internal val catalogsList = mutableMapOf<String, String?>()
  internal val toolBuildsList = mutableListOf<String>()

  /**
   * Configures additional version catalogs to be registered alongside workspace defaults.
   *
   * @param action Configuration block applied to [CatalogsDsl].
   */
  public fun catalogs(action: Action<CatalogsDsl>): Unit {
    val dsl = CatalogsDsl(catalogsList)
    action.execute(dsl)
  }

  /**
   * Configures relative paths of shared Gradle tool builds to include in plugin management.
   *
   * @param action Configuration block applied to [ToolBuildsDsl].
   */
  public fun toolBuilds(action: Action<ToolBuildsDsl>): Unit {
    val dsl = ToolBuildsDsl(toolBuildsList)
    action.execute(dsl)
  }

  /** DSL scope for declaring version catalog names and optional TOML paths. */
  public class CatalogsDsl(private val map: MutableMap<String, String?>) {
    /**
     * Registers a catalog name, resolving to `gradle/<name>.versions.toml`.
     *
     * @param name Catalog accessor name.
     */
    public fun register(name: String): Unit {
      map[name] = null
    }

    /**
     * Registers a catalog name with a custom relative path from [projectRoot].
     *
     * @param name Catalog accessor name.
     * @param path Relative path to the `.versions.toml` file.
     */
    public fun register(name: String, path: String): Unit {
      map[name] = path
    }
  }

  /** DSL scope for declaring shared tool builds relative to [projectRoot]. */
  public class ToolBuildsDsl(private val list: MutableList<String>) {
    /**
     * Includes a tool build located at [relativePath] under [projectRoot].
     *
     * @param relativePath Relative path to the tool build directory.
     */
    public fun include(relativePath: String): Unit {
      list.add(relativePath)
    }
  }
}
