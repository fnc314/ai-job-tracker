package dev.fnc314.aijobtracker.gradle.catalog

import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependencyBundle
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.artifacts.VersionConstraint
import org.gradle.api.provider.Provider
import org.gradle.plugin.use.PluginDependency

/** Explicit binding between a Gradle version catalog name and its backing TOML file. */
internal enum class CatalogSource(
  /** Gradle version catalog name registered in settings. */
  internal val catalogName: String,
  /** Repository-relative path to the backing TOML file. */
  internal val tomlFile: String,
) {
  LIBS("libs", "gradle/libs.versions.toml"),
  TOOLS("tools", "gradle/tools.versions.toml"),
  LOCAL("local", "gradle/local.versions.toml"),
  VULNERABILITIES("vulnerabilities", "gradle/vulnerabilities.versions.toml"),
  ;

  /** Resolves the [VersionCatalog] corresponding to this source on [project]. */
  internal fun resolve(project: Project): VersionCatalog =
    project.extensions.getByType(VersionCatalogsExtension::class.java).named(catalogName)
}

/** Base typed contract for catalog entry lookups. Kept internal to prevent leaking to consuming buildscripts. */
internal sealed interface CatalogTypes<out T> {
  /** Version catalog source containing this entry. */
  val source: CatalogSource

  /** Key name of this entry within its backing version catalog. */
  val catalogKey: String

  /** Resolves this entry from the appropriate version catalog on [project]. */
  fun fromCatalog(project: Project): T

  /** Adds this library or bundle entry to dependency configuration [config] on [project]. */
  fun applyToConfig(
    project: Project,
    config: String,
  ) {
    project.run {
      dependencies.addProvider(
        config,
        when (this@CatalogTypes) {
          is VersionEntry, is PluginEntry -> project.provider { null }
          is LibraryEntry, is BundleEntry -> fromCatalog(project)
        },
      )
    }
  }

  /** Shorthand operator delegating to [fromCatalog] for [project]. */
  operator fun invoke(project: Project): T = fromCatalog(project)

  /** Catalog entry contract resolving to a [VersionConstraint]. */
  sealed interface VersionEntry : CatalogTypes<VersionConstraint> {
    override fun fromCatalog(project: Project): VersionConstraint =
      source.resolve(project).findVersion(catalogKey).orElseThrow {
        IllegalArgumentException("Missing version '$catalogKey' in ${source.tomlFile}")
      }

    /** Returns the version string defined in the catalog. */
    fun asString(project: Project): String = fromCatalog(project).requiredVersion

    /** Returns the version parsed as an integer (e.g. for compileSdk, JVM target). */
    fun asInt(project: Project): Int = asString(project).toInt()
  }

  /** Catalog entry contract resolving to a library dependency provider. */
  sealed interface LibraryEntry : CatalogTypes<Provider<MinimalExternalModuleDependency>> {
    override fun fromCatalog(project: Project): Provider<MinimalExternalModuleDependency> =
      source.resolve(project).findLibrary(catalogKey).orElseThrow {
        IllegalArgumentException("Missing library '$catalogKey' in ${source.tomlFile}")
      }
  }

  /** Catalog entry contract resolving to a dependency bundle provider. */
  sealed interface BundleEntry : CatalogTypes<Provider<ExternalModuleDependencyBundle>> {
    override fun fromCatalog(project: Project): Provider<ExternalModuleDependencyBundle> =
      source.resolve(project).findBundle(catalogKey).orElseThrow {
        IllegalArgumentException("Missing bundle '$catalogKey' in ${source.tomlFile}")
      }
  }

  /** Catalog entry contract resolving to a Gradle plugin dependency provider. */
  sealed interface PluginEntry : CatalogTypes<Provider<PluginDependency>> {
    override fun fromCatalog(project: Project): Provider<PluginDependency> =
      source.resolve(project).findPlugin(catalogKey).orElseThrow {
        IllegalArgumentException("Missing plugin '$catalogKey' in ${source.tomlFile}")
      }
  }

  /** Strongly-typed version constraints from `gradle/libs.versions.toml`. */
  enum class LibsVersions(
    override val catalogKey: String,
  ) : VersionEntry {
    JVM_TOOLCHAIN(catalogKey = "jvm-toolchain"),
    JVM_TARGET(catalogKey = "jvm-target"),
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

    override val source: CatalogSource get() = CatalogSource.LIBS
  }

  /** Strongly-typed library coordinates from `gradle/libs.versions.toml`. */
  enum class LibsLibraries(
    override val catalogKey: String,
  ) : LibraryEntry {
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

    override val source: CatalogSource get() = CatalogSource.LIBS
  }

  /** Strongly-typed dependency bundles from `gradle/libs.versions.toml`. */
  enum class LibsBundles(
    override val catalogKey: String,
  ) : BundleEntry {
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

    override val source: CatalogSource get() = CatalogSource.LIBS
  }

  /** Strongly-typed plugin dependencies from `gradle/libs.versions.toml`. */
  enum class LibsPlugins(
    override val catalogKey: String,
  ) : PluginEntry {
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

    override val source: CatalogSource get() = CatalogSource.LIBS
  }

  /** Strongly-typed plugin declarations from `gradle/tools.versions.toml`. */
  enum class ToolsPlugins(
    override val catalogKey: String,
  ) : PluginEntry {
    DOCS_LEAF("docs-leaf"),
    PROJECTS_SKILL_TOOL("projects-skill-tool"),
    PROJECTS_DETEKT("projects-detekt"),
    PROJECTS_DETEKT_AGGREGATE("projects-detekt-aggregate"),
    PROJECTS_BACKEND_SERVICE("projects-backend-service"),
    PROJECTS_KOTLIN_JVM("projects-kotlin-jvm"),
    ;

    override val source: CatalogSource get() = CatalogSource.TOOLS
  }

  /** Strongly-typed local module coordinates from `gradle/local.versions.toml`. */
  enum class LocalLibraries(
    override val catalogKey: String,
  ) : LibraryEntry {
    RECORDS_PROTO(catalogKey = "records-proto"),
    RECORDS_PARSER(catalogKey = "records-parser"),
    ;

    override val source: CatalogSource get() = CatalogSource.LOCAL
  }

  /** Strongly-typed security constraint coordinates from `gradle/vulnerabilities.versions.toml`. */
  enum class VulnerabilitiesLibraries(
    override val catalogKey: String,
  ) : LibraryEntry {
    BCPKIX_JDK18ON(catalogKey = "bcpkix-jdk18on"),
    BCPROV_JDK18ON(catalogKey = "bcprov-jdk18on"),
    COMMONS_LANG3(catalogKey = "commons-lang3"),
    GUAVA(catalogKey = "guava"),
    HTTPCLIENT(catalogKey = "httpclient"),
    JACKSON_CORE(catalogKey = "jackson-core"),
    JACKSON_DATABIND(catalogKey = "jackson-databind"),
    JDOM2(catalogKey = "jdom2"),
    JOSE4J(catalogKey = "jose4j"),
    OPENTELEMETRY_API(catalogKey = "opentelemetry-api"),
    ;

    override val source: CatalogSource get() = CatalogSource.VULNERABILITIES
  }
}

/** Extension to retrieve the 'libs' VersionCatalog (internal). */
internal val Project.libsVersionCatalog: VersionCatalog
  get() = CatalogSource.LIBS.resolve(this)

/** Extension to retrieve the 'tools' VersionCatalog (internal). */
internal val Project.toolsVersionCatalog: VersionCatalog
  get() = CatalogSource.TOOLS.resolve(this)

/** Extension to retrieve the 'local' VersionCatalog (internal). */
internal val Project.localVersionCatalog: VersionCatalog
  get() = CatalogSource.LOCAL.resolve(this)

/** Convenience lookup extension on Project (internal). */
internal fun <T> Project.fromCatalog(catalogType: CatalogTypes<T>): T = catalogType.fromCatalog(this)
