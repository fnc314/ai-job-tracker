package dev.fnc314.aijobtracker.gradle.plugins.functional

import dev.fnc314.aijobtracker.gradle.plugins.config.ProjectCoordinatesConventionPlugin
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Copy
import org.gradle.api.tasks.bundling.Zip

/**
 * Configuration DSL extension for [BrowserExtensionConventionPlugin].
 *
 * Allows each browser target module (`chromium`, `firefox`, `safari`) to declare its target name,
 * manifest customizations, archive format, and required storefront credentials while sharing the
 * same Configuration-Cache-safe `browser-extensions` task graph.
 */
public abstract class BrowserExtensionDsl {
  /** Logical browser target identifier (e.g. `chromium`, `firefox`, `safari`). */
  public abstract val targetName: Property<String>

  /** Storefront display name used in publication error messages (e.g. `Chrome Web Store`). */
  public abstract val storefrontName: Property<String>

  /** Archive file extension for distribution packaging (`zip` or `xpi`). */
  public abstract val archiveExtension: Property<String>

  /** Repository version stamped into the generated `manifest.json` and archive filename. */
  public abstract val extensionVersion: Property<String>

  /** Shared `manifest.template.json` file located in `browser-extensions/core`. */
  public abstract val manifestTemplate: RegularFileProperty

  /** Browser-specific JSON snippet substituted into `{{BROWSER_SPECIFIC}}` (optional for Safari). */
  public abstract val browserSpecificManifestBlock: Property<String>

  /** Environment variable names required before storefront publication can execute. */
  public abstract val requiredPublishEnvVars: ListProperty<String>
}

/**
 * Convention plugin registering standardized `browser-extensions` tasks for MV3 browser targets:
 *
 * - `generateBrowserExtensionManifest`
 * - `packageBrowserExtension`
 * - `zipBrowserExtension`
 * - `publishBrowserExtension`
 */
public class BrowserExtensionConventionPlugin : Plugin<Project> {
  /**
   * Applies the `base` plugin, registers the `browserExtension` DSL extension, and wires all
   * `browser-extensions` tasks on [target].
   *
   * @param target Gradle project representing a browser extension target.
   */
  override fun apply(target: Project) {
    target.pluginManager.apply("base")
    target.pluginManager.apply(ProjectCoordinatesConventionPlugin::class.java)
    target.pluginManager.apply("dev.fnc314.aijobtracker.gradletools.docs.leaf")

    val extension = target.extensions.create("browserExtension", BrowserExtensionDsl::class.java)
    extension.targetName.convention(target.name)
    extension.storefrontName.convention("${target.name} Storefront")
    extension.archiveExtension.convention("zip")
    extension.extensionVersion.convention(target.provider { target.version.toString() })
    extension.manifestTemplate.convention(target.layout.projectDirectory.file("../core/manifest.template.json"))
    extension.browserSpecificManifestBlock.convention("")
    extension.requiredPublishEnvVars.convention(emptyList())

    val generatedManifestDir = target.layout.buildDirectory.dir("generated/manifest")
    val distDir = target.layout.buildDirectory.dir("dist")
    val distributionsDir = target.layout.buildDirectory.dir("distributions")

    val generateManifest = target.tasks.register("generateBrowserExtensionManifest") { task ->
      task.group = TASK_GROUP
      task.description = "Generates MV3 manifest.json from the shared core template and repository version."
      val templateFile = extension.manifestTemplate
      val versionProp = extension.extensionVersion
      val specificBlockProp = extension.browserSpecificManifestBlock
      val outDir = generatedManifestDir
      task.inputs.file(templateFile)
      task.inputs.property("version", versionProp)
      task.inputs.property("browserSpecific", specificBlockProp)
      task.outputs.dir(outDir)
      task.doLast {
        val dir = outDir.get().asFile
        dir.mkdirs()
        val rendered = templateFile.get().asFile.readText()
          .replace("{{VERSION}}", versionProp.get())
          .replace("{{BROWSER_SPECIFIC}}", specificBlockProp.get())
        dir.resolve("manifest.json").writeText(rendered)
      }
    }

    val packageExtension = target.tasks.register("packageBrowserExtension", Copy::class.java) { task ->
      task.group = TASK_GROUP
      task.description = "Packages the MV3 browser extension into build/dist for local unpacked loading."
      task.dependsOn(generateManifest)
      task.from(generatedManifestDir)
      task.into(distDir)
    }

    val zipExtension = target.tasks.register("zipBrowserExtension", Zip::class.java) { task ->
      task.group = TASK_GROUP
      task.description = "Creates a storefront-ready browser extension archive in build/distributions."
      task.dependsOn(packageExtension)
      task.from(distDir)
      task.archiveFileName.set(
        extension.targetName.zip(extension.extensionVersion) { name, ver ->
          "$name-extension-$ver"
        }.zip(extension.archiveExtension) { base, ext ->
          "$base.$ext"
        },
      )
      task.destinationDirectory.set(distributionsDir)
    }

    target.tasks.register("publishBrowserExtension") { task ->
      task.group = TASK_GROUP
      task.description = "Placeholder task for publishing the packaged browser extension to its storefront."
      task.dependsOn(zipExtension)
      val storefrontProp = extension.storefrontName
      val requiredEnvProp = extension.requiredPublishEnvVars
      val archiveFileProp = zipExtension.flatMap { it.archiveFile }
      task.doLast {
        val missing = requiredEnvProp.get().filter { System.getenv(it).isNullOrBlank() }
        if (missing.isNotEmpty()) {
          throw GradleException(
            "${storefrontProp.get()} publication is not yet configured. " +
              "Missing env vars: ${missing.joinToString(", ")}. " +
              "Packaged archive is ready at ${archiveFileProp.get().asFile.path}.",
          )
        }
      }
    }
  }

  private companion object {
    private const val TASK_GROUP: String = "browser-extensions"
  }
}
