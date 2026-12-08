package dev.fnc314.aijobtracker.gradle.plugins.config.kotlin

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.jetbrains.compose.DependencyCompatibilityExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import dev.fnc314.aijobtracker.gradle.catalog.CatalogTypes
import dev.fnc314.aijobtracker.gradle.plugins.config.ComposeDependenciesConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.functional.ComposeConventionPlugin
import dev.fnc314.aijobtracker.gradle.plugins.configureKotlinMultiplatformExtension
import dev.fnc314.aijobtracker.gradle.plugins.hasKotlinPlugin

private val KOTLIN_OPT_INS = setOf(
    "kotlin.time.ExperimentalTime",
    "kotlin.uuid.ExperimentalUuidApi",
    "kotlin.contracts.ExperimentalContracts",

    "kotlinx.coroutines.ExperimentalCoroutinesApi",
    "kotlinx.serialization.ExperimentalSerializationApi",
)

internal sealed interface KotlinConfigConventionPlugin : Plugin<Project> {
    /** Set of compiler opt-in annotations configured across Kotlin source sets. */
    public val optIns: Set<String> get() = KOTLIN_OPT_INS

    /** Additional configuration lambda applied to KotlinMultiplatformExtension. */
    public val furtherConfig: context(Project) KotlinMultiplatformExtension.() -> Unit
        get() = {}

    /** Base convention plugin applying Kotlin Multiplatform conventions. */
    public abstract class Base constructor() : KotlinConfigConventionPlugin {
        final override fun apply(target: Project) {
            if (target.hasKotlinPlugin) {
                context(target) {
                    target.configureKotlinMultiplatformExtension(
                        optIns = optIns,
                        furtherConfig = furtherConfig
                    )
                    target.configurations.matching {
                        it.name == "implementation" || it.name == "commonMainImplementation"
                    }.configureEach { config ->
                        CatalogTypes.VulnerabilitiesLibraries.entries.forEach { entry ->
                            target.dependencies.constraints.add(config.name, entry.fromCatalog(target))
                        }
                    }
                }
            }
        }
    }

    /** Convention plugin applying Compose Multiplatform dependencies and compiler configuration. */
    public abstract class ComposeUI constructor() : Base() {

        override val furtherConfig: context(Project) KotlinMultiplatformExtension.() -> Unit
            get() = {
                val project = contextOf<Project>()
                project.logger.lifecycle("Configuring Compose dependencies for project ${project.name}...")
                project.pluginManager.apply(CatalogTypes.LibsPlugins.COMPOSE_MULTIPLATFORM(project).get().pluginId)
                project.pluginManager.apply(CatalogTypes.LibsPlugins.COMPOSE_COMPILER(project).get().pluginId)
                project.extensions.configure(org.jetbrains.compose.ComposeExtension::class.java) { compose ->
                    compose.extensions.configure(DependencyCompatibilityExtension::class.java) {
                        it.exclude("io.coil-kt.coil3")
                    }
                }

                val composeExt = project.extensions.findByType(org.jetbrains.compose.ComposeExtension::class.java)
                (composeExt as? org.gradle.api.plugins.ExtensionAware)?.extensions?.findByType(org.jetbrains.compose.resources.ResourcesExtension::class.java)?.let { resExt ->
                    val cleanPath = project.path.removePrefix(":").removePrefix("frontend:").replace(":", "_").replace("-", "_")
                    resExt.packageOfResClass = "dev.fnc314.aijobtracker.frontend.$cleanPath.generated.resources"
                }

                sourceSets.getByName("commonMain").dependencies {
                    implementation(CatalogTypes.LibsBundles.COMPOSE_UI(project))
                    implementation(CatalogTypes.LibsBundles.COIL(project))
                    implementation(CatalogTypes.LibsBundles.MATERIAL3_ADAPTIVE(project))
                }

                project.dependencies.add("androidMainImplementation", CatalogTypes.LibsBundles.COMPOSE_TOOLING(project))
                project.dependencies.add("androidMainImplementation", CatalogTypes.LibsBundles.COMPOSE_BOM(project))
            }
        override val optIns: Set<String> = KOTLIN_OPT_INS + setOf(
            "androidx.compose.ui.ExperimentalComposeUiApi",
            "androidx.compose.animation.ExperimentalAnimationApi",

            "androidx.compose.foundation.ExperimentalFoundationApi",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",

            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi",
        )
    }
}
