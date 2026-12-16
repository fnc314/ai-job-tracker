package dev.fnc314.aijobtracker.gradle.plugins

import dev.fnc314.aijobtracker.gradle.catalog.CatalogTypes
import org.gradle.api.Project
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation
import org.jetbrains.kotlin.gradle.plugin.KotlinSourceSet

/** Returns the `commonMain` Kotlin source set. */
internal val KotlinMultiplatformExtension.commonMain: KotlinSourceSet
  get() = sourceSets.getByName("commonMain")

/** Configures and returns the `commonMain` Kotlin source set. */
internal fun KotlinMultiplatformExtension.commonMain(configure: KotlinSourceSet.() -> Unit): KotlinSourceSet =
  commonMain.apply(configure)

/** Returns the `commonTest` Kotlin source set. */
internal val KotlinMultiplatformExtension.commonTest: KotlinSourceSet
  get() = sourceSets.getByName("commonTest")

/** Configures and returns the `commonTest` Kotlin source set. */
internal fun KotlinMultiplatformExtension.commonTest(configure: KotlinSourceSet.() -> Unit): KotlinSourceSet =
  commonTest.apply(configure)

/** Returns the `jvmMain` Kotlin source set if present on this project. */
internal val KotlinMultiplatformExtension.jvmMain: KotlinSourceSet?
  get() = sourceSets.findByName("jvmMain")

/** Configures and returns the `jvmMain` Kotlin source set if present. */
internal fun KotlinMultiplatformExtension.jvmMain(configure: KotlinSourceSet.() -> Unit): KotlinSourceSet? =
  jvmMain?.apply(configure)

/** Returns the `iosMain` Kotlin source set if present on this project. */
internal val KotlinMultiplatformExtension.iosMain: KotlinSourceSet?
  get() = sourceSets.findByName("iosMain")

/** Configures the `iosMain` Kotlin source set if present. */
internal fun KotlinMultiplatformExtension.iosMain(configure: KotlinSourceSet.() -> Unit) {
  iosMain?.apply(configure)
}

/** Returns the project's [KotlinMultiplatformExtension]. */
internal val Project.kotlinMultiplatform: KotlinMultiplatformExtension
  get() = extensions.getByType(KotlinMultiplatformExtension::class.java)

/** Configures the project's [KotlinMultiplatformExtension]. */
internal inline fun Project.kotlinMultiplatform(crossinline configure: KotlinMultiplatformExtension.() -> Unit) {
  kotlinMultiplatform.configure()
}

/** Returns whether either the Kotlin JVM or Kotlin Multiplatform plugin is applied. */
internal val Project.hasKotlinPlugin: Boolean
  get() = plugins.let {
    it.hasPlugin(
      CatalogTypes.LibsPlugins.KOTLIN_JVM(this).get().pluginId,
    ) ||
      it.hasPlugin(
        CatalogTypes.LibsPlugins.KOTLIN_MULTIPLATFORM(this).get().pluginId,
      )
  }

/** Returns whether an Android application or multiplatform library plugin is applied. */
internal val Project.hasAndroidPlugin: Boolean
  get() = plugins.let {
    it.hasPlugin(
      CatalogTypes.LibsPlugins.ANDROID_APPLICATION(this).get().pluginId,
    ) ||
      it.hasPlugin(
        CatalogTypes.LibsPlugins.ANDROID_MULTIPLATFORM_LIBRARY(this).get().pluginId,
      )
  }

/**
 * Initializes the [KotlinMultiplatformExtension] on the receiver [Project]
 *
 * @param optIns A [Set] of fully-qualified opt-in annotations to apply to all Kotlin source sets
 * @receiver A [Project] instance
 */
@OptIn(
  ExperimentalAbiValidation::class,
  ExperimentalKotlinGradlePluginApi::class,
)
internal inline fun Project.configureKotlinMultiplatformExtension(
  optIns: Set<String> = emptySet(),
  crossinline furtherConfig: context(Project) KotlinMultiplatformExtension.() -> Unit = {},
) {
  this@configureKotlinMultiplatformExtension.kotlinMultiplatform {
    dependencies {

    }
    explicitApi()
    abiValidation {
      it.referenceDumpDir.set(
        this@configureKotlinMultiplatformExtension.layout.projectDirectory.dir("api"),
      )
    }
    jvmToolchain(
      CatalogTypes.LibsVersions.JVM_TOOLCHAIN.asInt(project = this@configureKotlinMultiplatformExtension),
    )
    compilerOptions {
      verbose.set(true)
      apiVersion.set(
        this@configureKotlinMultiplatformExtension.kotlinApiAndLanguageVersion,
      )
      languageVersion.set(
        this@configureKotlinMultiplatformExtension.kotlinApiAndLanguageVersion,
      )
      optIn.set(optIns)
    }
    context(with = this@configureKotlinMultiplatformExtension) {
      furtherConfig()
    }
  }
}

/** Returns the Kotlin API and language [KotlinVersion] derived from the catalog Kotlin version. */
internal val Project.kotlinApiAndLanguageVersion: KotlinVersion
  get() = CatalogTypes.LibsVersions.KOTLIN.asString(project = this).let {
    KotlinVersion.fromVersion(it.substringBeforeLast("."))
  }
