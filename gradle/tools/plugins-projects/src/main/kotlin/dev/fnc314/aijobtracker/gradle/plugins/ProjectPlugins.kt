package dev.fnc314.aijobtracker.gradle.plugins

import com.android.build.api.variant.AndroidComponentsExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.KotlinMultiplatformAndroidComponentsExtension
import com.android.build.api.variant.LibraryAndroidComponentsExtension
import com.android.build.gradle.AppPlugin
import com.android.build.gradle.LibraryPlugin
import com.android.build.gradle.api.KotlinMultiplatformAndroidPlugin
import dev.fnc314.aijobtracker.gradle.catalog.CatalogTypes
import dev.fnc314.aijobtracker.gradle.catalog.fromCatalog
import org.gradle.api.Plugin
import org.gradle.api.Project

/** Common internal contract providing typed catalog access and execution hooks. */
internal interface BaseConventionPlugin {
  /** Resolves [item] from the configured version catalogs on the receiver [Project]. */
  fun <T> Project.fromCatalog(item: CatalogTypes<T>): T = item.fromCatalog(this)

  /** Applies this convention plugin's configuration to the receiver [Project]. */
  fun Project.configurePlugin(): Unit
}

/** Typed internal contract for AGP-integrated plugins. */
internal interface ProjectPlugins<
  AndroidPlugin : Plugin<Project>,
  Ext : AndroidComponentsExtension<*, *, *>,
> : BaseConventionPlugin {

  /** Android components extension class exposed by [pluginClass]. */
  val extensionClass: Class<Ext>

  /** Underlying Android Gradle Plugin class associated with this contract. */
  val pluginClass: Class<AndroidPlugin>

  /** Retrieves the typed Android components extension registered on the receiver [Project]. */
  fun Project.androidExtension(): Ext = extensions.getByType(extensionClass)

  /** Contract specialization for Android application projects. */
  interface AndroidApplication : ProjectPlugins<AppPlugin, ApplicationAndroidComponentsExtension> {
    override val pluginClass: Class<AppPlugin> get() = AppPlugin::class.java
    override val extensionClass: Class<ApplicationAndroidComponentsExtension>
      get() = ApplicationAndroidComponentsExtension::class.java
  }

  /** Contract specialization for Android library projects. */
  interface AndroidLibrary : ProjectPlugins<LibraryPlugin, LibraryAndroidComponentsExtension> {
    override val pluginClass: Class<LibraryPlugin> get() = LibraryPlugin::class.java
    override val extensionClass: Class<LibraryAndroidComponentsExtension>
      get() = LibraryAndroidComponentsExtension::class.java
  }

  /** Contract specialization for Kotlin Multiplatform Android library projects. */
  interface MultiplatformLibrary :
    ProjectPlugins<KotlinMultiplatformAndroidPlugin, KotlinMultiplatformAndroidComponentsExtension> {
    override val pluginClass: Class<KotlinMultiplatformAndroidPlugin>
      get() = KotlinMultiplatformAndroidPlugin::class.java
    override val extensionClass: Class<KotlinMultiplatformAndroidComponentsExtension>
      get() = KotlinMultiplatformAndroidComponentsExtension::class.java
  }
}
