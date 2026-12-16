package dev.fnc314.aijobtracker.gradle.plugins.functional

import dev.fnc314.aijobtracker.gradle.catalog.CatalogTypes
import dev.fnc314.aijobtracker.gradle.plugins.BaseConventionPlugin
import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.ArchiveOperations
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.plugins.ApplicationPlugin
import org.gradle.api.plugins.BasePluginExtension
import org.gradle.api.plugins.JavaApplication
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.SourceSet
import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.bundling.Jar
import org.gradle.work.DisableCachingByDefault
import java.io.File
import java.util.zip.ZipFile
import javax.inject.Inject

/**
 * Functional convention plugin for Kotlin/JVM CLI skills that compile to on-the-fly executable
 * fat JARs and remain consumable as thin library JARs by `backend:service`.
 */
public class SkillToolConventionPlugin @Inject constructor(
  private val archiveOperations: ArchiveOperations,
) : Plugin<Project>,
  BaseConventionPlugin {

  /**
   * Applies Kotlin/JVM, serialization, application, unique archive naming, shared skill
   * dependencies, and the `skillJar` packaging task to [target].
   *
   * @param target Gradle project representing an individual skill tool.
   */
  public override fun apply(target: Project): Unit {
    target.configurePlugin()
  }

  override fun Project.configurePlugin() {
    plugins.apply(KotlinJvmConventionPlugin::class.java)
    plugins.apply(CatalogTypes.LibsPlugins.KOTLIN_SERIALIZATION(this).get().pluginId)
    plugins.apply(ApplicationPlugin::class.java)

    val uniqueArchiveName = path.removePrefix(":").replace(":", "-").ifBlank { name }
    extensions.configure(BasePluginExtension::class.java) { base ->
      base.archivesName.set(uniqueArchiveName)
    }

    CatalogTypes.LocalLibraries.RECORDS_PROTO.applyToConfig(this, "implementation")
    CatalogTypes.LocalLibraries.RECORDS_PARSER.applyToConfig(this, "implementation")
    CatalogTypes.LibsLibraries.PROTOBUF_KOTLIN.applyToConfig(this, "implementation")
    CatalogTypes.LibsLibraries.CLIKT.applyToConfig(this, "implementation")
    CatalogTypes.LibsLibraries.KOTLINX_COROUTINES_CORE.applyToConfig(this, "implementation")
    CatalogTypes.LibsLibraries.KOTLINX_SERIALIZATION_JSON.applyToConfig(this, "implementation")

    val skillToolExt = extensions.create("skillTool", SkillToolExtension::class.java)
    SkillToolId.fromGradlePath(path)?.let { inferredId ->
      skillToolExt.id.convention(inferredId)
    }

    configureSkillJarTasks(skillToolExt)
  }

  private fun Project.configureSkillJarTasks(skillToolExt: SkillToolExtension) {
    val runtimeConfig = configurations.named("runtimeClasspath")
    val sourceSets = extensions.getByType(SourceSetContainer::class.java)
    val mainSourceSet = sourceSets.getByName(SourceSet.MAIN_SOURCE_SET_NAME)
    val applicationExt = extensions.getByType(JavaApplication::class.java)
    val defaultJarName = provider { "$name-skill.jar" }
    val servicesOutputDir = layout.buildDirectory.dir("tmp/skillJarServices")

    val mergeServicesTask = tasks.register("prepareSkillJarServices", MergeServiceFilesTask::class.java) { task ->
      task.group = "build"
      task.description = "Merges META-INF/services descriptors for executable skill JAR packaging."
      task.classpathFiles.from(runtimeConfig)
      task.classpathFiles.from(mainSourceSet.resources.srcDirs)
      task.outputDirectory.set(servicesOutputDir)
    }

    val archiveOps = archiveOperations
    val mainClassProp = applicationExt.mainClass

    tasks.register("skillJar", Jar::class.java) { jarTask ->
      jarTask.group = "build"
      jarTask.description = "Assembles an executable fat JAR for local on-the-fly skill execution."
      jarTask.dependsOn(mergeServicesTask, tasks.named("classes"))
      jarTask.archiveFileName.set(
        skillToolExt.id.map { "${it.slug}-skill.jar" }.orElse(defaultJarName),
      )
      jarTask.duplicatesStrategy = DuplicatesStrategy.EXCLUDE
      jarTask.inputs.property("mainClass", mainClassProp.orElse(""))

      jarTask.from(mainSourceSet.output)
      jarTask.from(mergeServicesTask.flatMap { it.outputDirectory })
      jarTask.from(
        runtimeConfig.map { cfg ->
          cfg.files.map { entry ->
            if (entry.isDirectory) entry else archiveOps.zipTree(entry)
          }
        },
      ) { spec ->
        spec.exclude(
          "META-INF/*.SF",
          "META-INF/*.DSA",
          "META-INF/*.RSA",
          "META-INF/MANIFEST.MF",
          "META-INF/services/**",
        )
      }

      jarTask.doFirst {
        val mainClass = mainClassProp.orNull.orEmpty()
        if (mainClass.isNotBlank()) {
          jarTask.manifest.attributes["Main-Class"] = mainClass
        }
      }
    }
  }
}

/**
 * Merges `META-INF/services/<interface>` files across runtime JARs and local resource directories so
 * service loaders (Ktor CIO engines, Protobuf providers) resolve all implementations in fat JARs.
 */
@DisableCachingByDefault(because = "Fast local descriptor merge before fat-JAR packaging")
internal abstract class MergeServiceFilesTask : DefaultTask() {
  /** Runtime classpath archives and resource directories scanned for service descriptors. */
  @get:InputFiles
  @get:Classpath
  internal abstract val classpathFiles: ConfigurableFileCollection

  /** Output directory where merged `META-INF/services/` descriptors are written. */
  @get:OutputDirectory
  internal abstract val outputDirectory: DirectoryProperty

  /** Scans [classpathFiles] and writes deduplicated service loader files into [outputDirectory]. */
  @TaskAction
  internal fun merge(): Unit {
    val outRoot = outputDirectory.get().asFile
    outRoot.deleteRecursively()
    val servicesOut = File(outRoot, SERVICES_PREFIX)
    val merged = linkedMapOf<String, LinkedHashSet<String>>()

    for (entry in classpathFiles.files) {
      if (!entry.exists()) continue
      if (entry.isDirectory) {
        collectFromDirectory(entry, merged)
      } else if (entry.extension.equals("jar", ignoreCase = true) || entry.extension.equals("zip", ignoreCase = true)) {
        collectFromArchive(entry, merged)
      }
    }

    if (merged.isNotEmpty()) {
      servicesOut.mkdirs()
      for ((serviceName, lines) in merged) {
        File(servicesOut, serviceName).writeText(lines.joinToString(separator = "\n", postfix = "\n"))
      }
    }
  }

  private fun collectFromDirectory(
    dir: File,
    merged: MutableMap<String, LinkedHashSet<String>>,
  ) {
    val servicesDir = File(dir, SERVICES_PREFIX)
    if (!servicesDir.isDirectory) return
    servicesDir.listFiles()
      ?.filter { it.isFile }
      ?.forEach { file ->
        appendLines(file.name, file.readLines(), merged)
      }
  }

  private fun collectFromArchive(
    archive: File,
    merged: MutableMap<String, LinkedHashSet<String>>,
  ) {
    ZipFile(archive).use { zip ->
      val entries = zip.entries()
      while (entries.hasMoreElements()) {
        val zipEntry = entries.nextElement()
        if (!zipEntry.isDirectory && zipEntry.name.startsWith(SERVICES_PREFIX)) {
          val serviceName = zipEntry.name.removePrefix(SERVICES_PREFIX)
          if (serviceName.isNotEmpty() && !serviceName.contains('/')) {
            val content = zip.getInputStream(zipEntry).bufferedReader().use { it.readLines() }
            appendLines(serviceName, content, merged)
          }
        }
      }
    }
  }

  private fun appendLines(
    serviceName: String,
    lines: List<String>,
    merged: MutableMap<String, LinkedHashSet<String>>,
  ) {
    val bucket = merged.getOrPut(serviceName) { linkedSetOf() }
    for (line in lines) {
      val trimmed = line.trim()
      if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
        bucket.add(trimmed)
      }
    }
  }

  private companion object {
    private const val SERVICES_PREFIX: String = "META-INF/services/"
  }
}
