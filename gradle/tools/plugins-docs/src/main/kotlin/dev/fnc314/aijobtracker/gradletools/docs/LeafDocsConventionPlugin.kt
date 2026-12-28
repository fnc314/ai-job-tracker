package dev.fnc314.aijobtracker.gradletools.docs

import org.gradle.api.Project
import org.gradle.api.tasks.PathSensitivity
import org.jetbrains.dokka.gradle.DokkaExtension
import org.jetbrains.dokka.gradle.engine.parameters.DokkaSourceSetSpec
import java.io.File
import java.net.URI

/**
 * Leaf documentation convention plugin applied to projects containing source code.
 *
 * Configures documentation generation, suppresses generated/duplicate source sets,
 * binds scoped external API documentation links, and sets up cacheable frontpiece README inclusions.
 */
public class LeafDocsConventionPlugin : DocsConventionPlugin() {
  override fun Project.configureDocs() {
    pluginManager.apply("org.jetbrains.dokka")

    val repositoryRootDirectory = repositoryRoot()
    val relativeProjectPath =
      projectDir.relativeTo(repositoryRootDirectory).path.replace(File.separatorChar, '/')
    val remoteProjectPath = if (relativeProjectPath == ".") "" else "/$relativeProjectPath"
    val remoteSourceUrl = URI.create("https://github.com/fnc314/ai-job-tracker/blob/main$remoteProjectPath")
    val scopeFlags = resolveExternalLinkScope()
    val platformPresence = resolveKmpPlatformPresence()

    extensions.configure(DokkaExtension::class.java) { dokka ->
      // Default to Gradle project name on first pass
      val modName = name
      dokka.dokkaPublications.named("html") { publication ->
        publication.moduleName.set(modName)
        publication.suppressInheritedMembers.set(true)
      }

      // Configure source set analysis, source links, and scoped external documentation links
      dokka.dokkaSourceSets.configureEach { sourceSet ->
        if (platformPresence.shouldSuppressSourceSet(sourceSet.name)) {
          sourceSet.suppress.set(true)
          sourceSet.classpath.setFrom(emptyList<Any>())
          return@configureEach
        }

        sourceSet.suppressGeneratedFiles.set(true)
        sourceSet.skipEmptyPackages.set(true)
        sourceSet.enableAndroidDocumentationLink.set(
          sourceSet.name.contains("android", ignoreCase = true),
        )

        sourceSet.sourceLink { sourceLink ->
          sourceLink.localDirectory.set(projectDir)
          sourceLink.remoteUrl.set(remoteSourceUrl)
          sourceLink.remoteLineSuffix.set("#L")
        }

        sourceSet.registerScopedExternalLinks(scopeFlags)
      }

      val readme = file("README.md")
      if (readme.exists()) {
        val generatedInclude = layout.buildDirectory.file("dokka/includes/module.md")
        val prepareTask =
          tasks.register("prepareDokkaModuleDocs") { task ->
            task.inputs.file(readme).withPathSensitivity(PathSensitivity.RELATIVE)
            task.outputs.file(generatedInclude)
            task.outputs.cacheIf { true }
            task.doLast {
              val original = readme.readText()
              val sanitized =
                original.lines().joinToString("\n") { line ->
                  if (line.trimStart().startsWith("#")) {
                    line
                      .replace(Regex("(?i)\\bmodule\\b"), "Subsystem")
                      .replace(Regex("(?i)\\bpackage\\b"), "Namespace")
                  } else {
                    line
                  }
                }
              val content =
                buildString {
                  appendLine("# Module $modName")
                  appendLine()
                  append(sanitized)
                }
              val outputFile = generatedInclude.get().asFile
              outputFile.parentFile.mkdirs()
              outputFile.writeText(content)
            }
          }

        val generatedIncludeOutput = prepareTask.map { generatedInclude.get() }
        dokka.dokkaPublications.named("html") { publication ->
          publication.includes.from(generatedIncludeOutput)
        }
        dokka.dokkaSourceSets.configureEach { sourceSet ->
          sourceSet.includes.from(generatedIncludeOutput)
        }
      }
    }
  }
}

private data class KmpPlatformPresence(
  private val isKmpProject: Boolean,
  private val hasAndroidSources: Boolean,
  private val hasJsSources: Boolean,
  private val hasWasmJsSources: Boolean,
  private val hasWebSources: Boolean,
  private val hasIosSources: Boolean,
) {
  /** Returns whether Dokka should suppress the given [sourceSetName] for this project. */
  internal fun shouldSuppressSourceSet(sourceSetName: String): Boolean {
    if (sourceSetName == "iosSimulatorArm64Main") {
      return true
    }
    if (!isKmpProject) {
      return false
    }
    return when (sourceSetName) {
      "androidMain" -> !hasAndroidSources
      "jsMain" -> !hasJsSources && !hasWebSources
      "wasmJsMain" -> !hasWasmJsSources && !hasWebSources
      "webMain" -> !hasWebSources && !hasJsSources && !hasWasmJsSources
      "iosMain", "iosArm64Main", "appleMain", "nativeMain" -> !hasIosSources
      else -> false
    }
  }
}

private fun Project.resolveKmpPlatformPresence(): KmpPlatformPresence {
  val hasCommonMain = hasSourceFiles("src/commonMain")
  val hasWebSources = hasSourceFiles("src/webMain")
  val hasIosSources =
    hasSourceFiles("src/iosMain") ||
      hasSourceFiles("src/iosArm64Main") ||
      hasSourceFiles("src/appleMain") ||
      hasSourceFiles("src/nativeMain")
  return KmpPlatformPresence(
    isKmpProject = hasCommonMain,
    hasAndroidSources = hasSourceFiles("src/androidMain"),
    hasJsSources = hasSourceFiles("src/jsMain"),
    hasWasmJsSources = hasSourceFiles("src/wasmJsMain"),
    hasWebSources = hasWebSources,
    hasIosSources = hasIosSources,
  )
}

private fun Project.hasSourceFiles(relativeDir: String): Boolean {
  val dir = file(relativeDir)
  if (!dir.isDirectory) return false
  return dir.walkTopDown().any { it.isFile && (it.extension == "kt" || it.extension == "java") }
}

/** Feature flags selecting which third-party external documentation links to register for a module. */
private data class ExternalLinkScope(
  /** Whether to register external links for CLI libraries (Clikt, Mordant). */
  internal val includeCli: Boolean,
  /** Whether to register external links for Ktor APIs. */
  internal val includeKtor: Boolean,
  /** Whether to register external links for AndroidX and Compose/Coil APIs. */
  internal val includeAndroidAndCompose: Boolean,
)

private fun Project.resolveExternalLinkScope(): ExternalLinkScope {
  val rootName = rootProject.name
  val projectPath = path
  val isFrontend = rootName == "frontend" || projectPath.startsWith(":frontend")
  val isBackend = rootName == "backend" || projectPath.startsWith(":backend")
  val isTools = rootName.contains("tools") || projectPath.contains("plugins-")
  val isDomainOrLoggingOnly =
    projectPath.endsWith(":domain") || projectPath.endsWith(":logging")

  return ExternalLinkScope(
    includeCli = isBackend || isTools || projectPath.contains("cli") || projectPath.contains("skills"),
    includeKtor =
      isBackend ||
        projectPath.contains("network") ||
        projectPath.contains("data") ||
        projectPath.contains("auth") ||
        projectPath.contains("skills") ||
        projectPath.contains("apps"),
    includeAndroidAndCompose = isFrontend && !isDomainOrLoggingOnly,
  )
}

private fun DokkaSourceSetSpec.registerScopedExternalLinks(scope: ExternalLinkScope) {
  externalDocumentationLinks.register("kotlinx-coroutines") { link ->
    link.url.set(URI.create("https://kotlinlang.org/api/kotlinx.coroutines/"))
    link.packageListUrl.set(URI.create("https://kotlinlang.org/api/kotlinx.coroutines/package-list"))
  }
  externalDocumentationLinks.register("kotlinx-serialization") { link ->
    link.url.set(URI.create("https://kotlinlang.org/api/kotlinx.serialization/"))
    link.packageListUrl.set(URI.create("https://kotlinlang.org/api/kotlinx.serialization/package-list"))
  }
  externalDocumentationLinks.register("kotlinx-datetime") { link ->
    link.url.set(URI.create("https://kotlinlang.org/api/kotlinx-datetime/"))
    link.packageListUrl.set(URI.create("https://kotlinlang.org/api/kotlinx-datetime/package-list"))
  }

  if (scope.includeCli) {
    val cliktResource =
      LeafDocsConventionPlugin::class.java.getResource(
        "/dev/fnc314/aijobtracker/gradletools/docs/packagelists/clikt/package-list",
      )
    externalDocumentationLinks.register("clikt") { link ->
      link.url.set(URI.create("https://ajalt.github.io/clikt/api/"))
      link.packageListUrl.set(
        cliktResource?.toURI() ?: URI.create("https://ajalt.github.io/clikt/api/package-list"),
      )
    }
    externalDocumentationLinks.register("mordant") { link ->
      link.url.set(URI.create("https://ajalt.github.io/mordant/api/"))
      link.packageListUrl.set(URI.create("https://ajalt.github.io/mordant/api/package-list"))
    }
  }

  if (scope.includeKtor) {
    externalDocumentationLinks.register("ktor") { link ->
      link.url.set(URI.create("https://api.ktor.io/"))
      link.packageListUrl.set(URI.create("https://api.ktor.io/package-list"))
    }
  }

  if (scope.includeAndroidAndCompose || name.contains("android", ignoreCase = true)) {
    externalDocumentationLinks.register("coil") { link ->
      link.url.set(URI.create("https://coil-kt.github.io/coil/api/"))
      link.packageListUrl.set(URI.create("https://coil-kt.github.io/coil/api/package-list"))
    }
    externalDocumentationLinks.register("androidx") { link ->
      link.url.set(URI.create("https://developer.android.com/reference/kotlin/androidx/"))
      link.packageListUrl.set(
        URI.create("https://developer.android.com/reference/kotlin/androidx/package-list"),
      )
    }
  }
}

private fun Project.repositoryRoot(): File =
  generateSequence(rootProject.projectDir) { it.parentFile }
    .firstOrNull { File(it, ".git").exists() }
    ?: rootProject.projectDir
