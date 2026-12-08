package dev.fnc314.aijobtracker.gradle.catalog

import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependencyBundle
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.artifacts.VersionConstraint
import org.gradle.api.provider.Provider
import org.gradle.plugin.use.PluginDependency

/** Base typed contract for catalog entry lookups. Kept internal to prevent leaking to consuming buildscripts. */
internal sealed interface CatalogTypes<out T> {
  val catalogKey: String

  fun fromCatalog(project: Project): T

  fun applyToConfig(
    project: Project,
    config: String,
  ) {
    project.run {
      dependencies.addProvider(
        config,
        when (this@CatalogTypes) {
          is Versions, is Plugins, is ToolsPlugins -> project.provider { null }
          is Libraries, is Bundles, is LocalLibraries -> fromCatalog(project)
        },
      )
    }
  }

  operator fun invoke(project: Project): T = fromCatalog(project)

  /** Strongly-typed version constraints from libs.versions.toml */
  enum class Versions(
    override val catalogKey: String,
  ) : CatalogTypes<VersionConstraint> {
    JVM_TOOLCHAIN(catalogKey = "jvm-toolchain"),
    ANDROID_BUILD_TOOLS(catalogKey = "android-build-tools"),
    ANDROID_COMPILE_SDK(catalogKey = "android-compile-sdk"),
    ANDROID_COMPILE_SDK_MINOR(catalogKey = "android-compile-sdk-minor"),
    ANDROID_MIN_SDK(catalogKey = "android-min-sdk"),
    ANDROID_TARGET_SDK(catalogKey = "android-target-sdk"),
    KOTLIN(catalogKey = "kotlin"),
    AGP(catalogKey = "agp"),
    NODE(catalogKey = "node"),
    DETEKT(catalogKey = "detekt"),
    ;

    override fun fromCatalog(project: Project): VersionConstraint =
      project.versionCatalog.findVersion(catalogKey).orElseThrow {
        IllegalArgumentException("Missing version '$catalogKey' in catalog")
      }

    /** Returns the version string defined in the catalog. */
    internal fun asString(project: Project): String = fromCatalog(project).requiredVersion

    /** Returns the version parsed as an integer (e.g. for compileSdk, JVM target). */
    internal fun asInt(project: Project): Int = asString(project).toInt()
  }

  /** Strongly-typed library coordinates from libs.versions.toml */
  enum class Libraries(
    override val catalogKey: String,
  ) : CatalogTypes<Provider<MinimalExternalModuleDependency>> {
    KOTLINX_COROUTINES_CORE(catalogKey = "kotlinx-coroutines-core"),
    KOTLINX_DATETIME(catalogKey = "kotlinx-datetime"),
    KOTLINX_SERIALIZATION_JSON(catalogKey = "kotlinx-serialization-json"),
    KOTLIN_TEST(catalogKey = "kotlin-test"),
    KOTLIN_TEST_JUNIT(catalogKey = "kotlin-testJunit"),
    KOTLINX_COROUTINES_TEST(catalogKey = "kotlinx-coroutines-test"),
    JUNIT(catalogKey = "junit"),
    MOCKK(catalogKey = "mockk"),
    KTOR_CLIENT_OKHTTP(catalogKey = "ktor-client-okhttp"),
    KTOR_CLIENT_CIO(catalogKey = "ktor-client-cio"),
    KTOR_CLIENT_DARWIN(catalogKey = "ktor-client-darwin"),
    KTOR_CLIENT_JS(catalogKey = "ktor-client-js"),
    KTOR_SERVER_CORE(catalogKey = "ktor-server-core"),
    KTOR_SERVER_NETTY(catalogKey = "ktor-server-netty"),
    FIREBASE_ADMIN(catalogKey = "firebase-admin"),
    COMPOSE_UI_TOOLING(catalogKey = "compose-uiTooling"),
    NAVIGATION_COMPOSE(catalogKey = "navigation-compose"),
    ANDROIDX_ROOM3_COMPILER(catalogKey = "androidx-room3-compiler"),
    KSP_GRADLE_PLUGIN(catalogKey = "ksp-gradle-plugin"),
    DOKKA_GRADLE_PLUGIN(catalogKey = "dokka-gradle-plugin"),
    DETEKT_RULES_KTLINT_WRAPPER(catalogKey = "detekt-rules-ktlint-wrapper"),
    COMPOSE_RULES_DETEKT(catalogKey = "compose-rules-detekt"),
    COMPOSE_CONSTRAINT_LAYOUT(catalogKey = "compose-constraint"),
    KONSIST(catalogKey = "konsist"),
    FIREBASE_BOM(catalogKey = "firebase-bom"),
    KMP_INSPECTOR_NOOP(catalogKey = "kmp-inspector-noop"),
    DESUGARING(catalogKey = "desugaring"),
    COMPOSE_BOM(catalogKey = "compose-bom"),
    CLIKT(catalogKey = "clikt"),
    PROTOBUF_KOTLIN(catalogKey = "protobuf-kotlin"),
    ;

    override fun fromCatalog(project: Project): Provider<MinimalExternalModuleDependency> =
      project.versionCatalog.findLibrary(catalogKey).orElseThrow {
        IllegalArgumentException("Missing library '$catalogKey' in catalog")
      }
  }

  /** Strongly-typed dependency bundles from libs.versions.toml */
  enum class Bundles(
    override val catalogKey: String,
  ) : CatalogTypes<Provider<ExternalModuleDependencyBundle>> {
    COMPOSE_UI("compose-ui"),
    COMPOSE_TOOLING("compose-tooling"),
    KTOR_CLIENT("ktor-client"),
    COIL("coil"),
    KOIN("koin"),
    KOIN_COMPILER("koin-compiler"),
    ANDROIDX_LIFECYCLE_COMPOSE("androidx-lifecycle-compose"),
    FIREBASE_ANDROID("firebase-android"),
    FIREBASE_JVM("firebase-jvm"),
    NAVIGATION3("navigation3"),
    TESTING("testing"),
    TESTING_JVM("testing-jvm"),
    TESTING_ANDROID("testing-android"),
    ROOM("room"),
    SQLITE_BUNDLED("sqlite-bundled"),
    SQLITE_WEB("sqlite-web"),
    KMP_INSPECTOR("kmp-inspector"),
    MATERIAL3_ADAPTIVE("material3-adaptive"),
    COMPOSE_BOM("compose-bom"),
    ;

    override fun fromCatalog(project: Project): Provider<ExternalModuleDependencyBundle> =
      project.versionCatalog.findBundle(catalogKey).orElseThrow {
        IllegalArgumentException("Missing bundle '$catalogKey' in catalog")
      }
  }

  /** Strongly-typed plugin dependencies from libs.versions.toml */
  enum class Plugins(
    override val catalogKey: String,
  ) : CatalogTypes<Provider<PluginDependency>> {
    KOTLIN_MULTIPLATFORM("kotlinMultiplatform"),
    KOTLIN_JVM("kotlinJvm"),
    KOTLIN_SERIALIZATION("kotlinSerialization"),
    ANDROID_APPLICATION("androidApplication"),
    ANDROID_MULTIPLATFORM_LIBRARY("androidMultiplatformLibrary"),
    COMPOSE_MULTIPLATFORM("composeMultiplatform"),
    COMPOSE_COMPILER("composeCompiler"),
    KOIN_COMPILER("koin-compiler"),
    KSP("ksp"),
    DETEKT("detekt"),
    GOOGLE_PLAY_SERVICES("google-play-services"),
    ;

    override fun fromCatalog(project: Project): Provider<PluginDependency> =
      project.versionCatalog.findPlugin(catalogKey).orElseThrow {
        IllegalArgumentException("Missing plugin '$catalogKey' in catalog")
      }
  }

  /** Strongly-typed plugin declarations from `gradle/tools.versions.toml`. */
  enum class ToolsPlugins(
    override val catalogKey: String,
  ) : CatalogTypes<Provider<PluginDependency>> {
    DOCS_LEAF("docs-leaf"),
    PROJECTS_SKILL_TOOL("projects-skill-tool"),
    PROJECTS_DETEKT("projects-detekt"),
    PROJECTS_DETEKT_AGGREGATE("projects-detekt-aggregate"),
    PROJECTS_BACKEND_SERVICE("projects-backend-service"),
    PROJECTS_KOTLIN_JVM("projects-kotlin-jvm"),
    ;

    override fun fromCatalog(project: Project): Provider<PluginDependency> =
      project.toolsVersionCatalog.findPlugin(catalogKey).orElseThrow {
        IllegalArgumentException("Missing plugin '$catalogKey' in tools catalog")
      }
  }

  /** Strongly-typed local module coordinates from `gradle/local.versions.toml`. */
  enum class LocalLibraries(
    override val catalogKey: String,
  ) : CatalogTypes<Provider<MinimalExternalModuleDependency>> {
    RECORDS_PROTO(catalogKey = "records-proto"),
    RECORDS_PARSER(catalogKey = "records-parser"),
    ;

    override fun fromCatalog(project: Project): Provider<MinimalExternalModuleDependency> =
      project.localVersionCatalog.findLibrary(catalogKey).orElseThrow {
        IllegalArgumentException("Missing library '$catalogKey' in local catalog")
      }
  }
}

/** Extension to retrieve the default 'libs' VersionCatalog (internal) */
internal val Project.versionCatalog: VersionCatalog
  get() = extensions.getByType(VersionCatalogsExtension::class.java).named("libs")

/** Extension to retrieve the 'tools' VersionCatalog (internal). */
internal val Project.toolsVersionCatalog: VersionCatalog
  get() = extensions.getByType(VersionCatalogsExtension::class.java).named("tools")

/** Extension to retrieve the 'local' VersionCatalog (internal). */
internal val Project.localVersionCatalog: VersionCatalog
  get() = extensions.getByType(VersionCatalogsExtension::class.java).named("local")

/** Convenience lookup extension on Project (internal) */
internal fun <T> Project.fromCatalog(catalogType: CatalogTypes<T>): T = catalogType.fromCatalog(this)