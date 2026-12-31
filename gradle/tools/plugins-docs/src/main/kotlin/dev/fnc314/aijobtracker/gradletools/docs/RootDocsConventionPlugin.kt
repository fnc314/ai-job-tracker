package dev.fnc314.aijobtracker.gradletools.docs

import dev.fnc314.aijobtracker.gradletools.docs.site.BuildDocsSiteTask
import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.jetbrains.dokka.gradle.DokkaExtension

/**
 * Root documentation convention plugin applied to the repository root project.
 *
 * Orchestrates top-level HTML publication, output directory targeting `dokka/`,
 * aggregates included build and subsystem node publications, and loads the
 * native [dev.fnc314.aijobtracker.gradletools.docs.tree.NavigationTreePlugin]
 * via Dokka's plugin SPI to organize multi-module navigation into a collapsible tree.
 */
public class RootDocsConventionPlugin : DocsConventionPlugin() {
  override fun Project.configureDocs() {
    pluginManager.apply("org.jetbrains.dokka")

    extensions.configure(DokkaExtension::class.java) { dokka ->
      dokka.dokkaPublications.named("html") { publication ->
        publication.moduleName.set("AI Job Tracker Documentation")
        publication.outputDirectory.set(layout.projectDirectory.dir("dokka"))
      }
    }

    // Conceal the Dokka plugin dependency by resolving it through the version catalog,
    // excluding Gradle plugins that are not runtime Dokka plugins.
    val versionCatalogs = extensions.getByType(VersionCatalogsExtension::class.java)
    val toolsCatalog = versionCatalogs.find("tools").orElseGet {
      versionCatalogs.named("local")
    }
    val docsPlugin = toolsCatalog.findLibrary("tools-plugins-docs").orElseThrow {
      IllegalStateException("Unable to resolve 'tools-plugins-docs' library from version catalogs")
    }
    val dep = dependencies.create(docsPlugin.get()) as ExternalModuleDependency
    dep.exclude(mapOf("group" to "org.jetbrains.dokka", "module" to "dokka-gradle-plugin"))
    dependencies.add("dokkaPlugin", dep)
    configurations.matching { it.name.startsWith("dokka") }.configureEach { config ->
      config.exclude(mapOf("group" to "org.jetbrains.dokka", "module" to "dokka-gradle-plugin"))
    }

    tasks.register("buildDocsSite", BuildDocsSiteTask::class.java) { task ->
      task.group = "documentation"
      task.description = "Assembles the static documentation site for GitHub Pages into build/gh-pages."
      val outputProp = providers.gradleProperty("siteOutput").orElse("build/gh-pages")
      val domainProp = providers.gradleProperty("siteDomain").orElse("ai-job-tracker.fnc314.dev")
      val navgraphProp = providers.gradleProperty("navgraphDir").orElse("build/docs/navgraph")

      val rootDir = layout.projectDirectory
      task.repoRoot.set(rootDir)
      task.outputDir.set(outputProp.map { rootDir.dir(it) })
      task.domain.set(domainProp)
      task.navgraphDir.set(navgraphProp.map { rootDir.dir(it) })
    }
  }
}


