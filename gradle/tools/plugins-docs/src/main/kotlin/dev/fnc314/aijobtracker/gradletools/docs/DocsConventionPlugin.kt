package dev.fnc314.aijobtracker.gradletools.docs

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.jetbrains.dokka.gradle.DokkaExtension
import org.jetbrains.dokka.gradle.engine.plugins.DokkaHtmlPluginParameters

/**
 * Base sealed class for all Documentation Convention Plugins in the 3-layer architecture.
 *
 * Applies the Dokka plugin with uniform generator isolation and shared cache configuration
 * across Root, Node, and Leaf projects so Gradle can reuse workers and external `package-list`
 * downloads efficiently. Direct subclasses define the behaviors for Root, Node, and Leaf layers.
 */
public sealed class DocsConventionPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    target.pluginManager.apply("org.jetbrains.dokka")
    target.configureSharedDokkaExecution()
    target.configureDocs()
  }

  /**
   * Internal configuration hook implemented by layer-specific plugins.
   */
  protected abstract fun Project.configureDocs()
}

private fun Project.configureSharedDokkaExecution() {
  val isolationMode =
    providers
      .gradleProperty("dokka.isolation")
      .orElse("process")
      .get()
      .lowercase()
  val workerMaxHeap =
    providers
      .gradleProperty("dokka.worker.maxHeapSize")
      .orElse("4g")
      .get()
  val workerMinHeap =
    providers
      .gradleProperty("dokka.worker.minHeapSize")
      .orElse("512m")
      .get()
  val offlineModeEnabled =
    providers
      .gradleProperty("dokka.offlineMode")
      .map { it.equals("true", ignoreCase = true) }
      .orElse(false)

  val sharedCacheDir = gradle.gradleUserHomeDir.resolve("caches/dokka")

  extensions.configure(DokkaExtension::class.java) { dokka ->
    dokka.dokkaCacheDirectory.set(sharedCacheDir)
    dokka.dokkaPublications.named("html") { publication ->
      publication.offlineMode.set(offlineModeEnabled)
    }
    dokka.pluginsConfiguration.named("html", DokkaHtmlPluginParameters::class.java) { html ->
      html.homepageLink.set("https://ai-job-tracker.fnc314.dev/")
    }

    when (isolationMode) {
      "classloader" -> {
        dokka.dokkaGeneratorIsolation.set(dokka.ClassLoaderIsolation())
      }

      else -> {
        dokka.dokkaGeneratorIsolation.set(
          dokka.ProcessIsolation {
            minHeapSize.set(workerMinHeap)
            maxHeapSize.set(workerMaxHeap)
          },
        )
      }
    }
  }
}
