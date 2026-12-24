import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.attributes.Attribute
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * Lightweight self-reporting task for `gradle/tools/plugins-*` included builds,
 * which cannot apply `ProjectBuildReportPlugin` directly without a plugin-build cycle.
 */
abstract class ReportToolBuildInfoTask : DefaultTask() {
  @get:Input
  abstract val reportJson: Property<String>

  @get:OutputFile
  abstract val outputFile: RegularFileProperty

  @TaskAction
  fun writeReport() {
    val target = outputFile.get().asFile
    target.parentFile?.mkdirs()
    target.writeText(reportJson.get())
  }
}

fun jsonEscape(raw: String): String =
  buildString(raw.length + 2) {
    append('"')
    for (ch in raw) {
      when (ch) {
        '"' -> append("\\\"")
        '\\' -> append("\\\\")
        '\b' -> append("\\b")
        '\u000C' -> append("\\f")
        '\n' -> append("\\n")
        '\r' -> append("\\r")
        '\t' -> append("\\t")
        else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
      }
    }
    append('"')
  }

fun buildToolProjectJson(target: Project): String {
  val safeProps = setOf("name", "group", "version", "path", "description", "defaultTasks", "status")
  val sensitive = listOf("token", "secret", "password", "key", "auth", "credential", "signing")
  val buildName = target.gradle.rootProject.name
  val localPath = target.path
  val fullPath = if (localPath == ":") ":$buildName" else ":$buildName$localPath"
  var rootGradle = target.gradle
  while (rootGradle.parent != null) {
    rootGradle = rootGradle.parent!!
  }
  val workspaceRootDir = rootGradle.rootProject.projectDir
  val projectDirRel =
    runCatching {
      target.projectDir.relativeTo(workspaceRootDir).path.replace(File.separatorChar, '/').ifEmpty { "." }
    }.getOrDefault(target.projectDir.name)

  val plugins = target.plugins.map { it::class.java.name }.distinct().sorted()
  val extensions =
    target.extensions.extensionsSchema.elements
      .map { it.name to it.publicType.simpleName }
      .sortedBy { it.first }
  val dependencies =
    target.configurations
      .flatMap { config ->
        config.dependencies.map { dep ->
          val kind = if (dep is ProjectDependency) "project" else "external"
          val targetPath =
            if (dep is ProjectDependency) {
              dep.path
            } else {
              listOfNotNull(dep.group, dep.name).joinToString(":")
            }
          listOf(config.name, kind, dep.group.orEmpty(), dep.name, dep.version.orEmpty(), targetPath)
        }
      }.distinct()
      .sortedWith(compareBy({ it[0] }, { it[1] }, { it[5] }))
  val tasks =
    target.tasks.names
      .sorted()
      .mapNotNull { taskName ->
        runCatching {
          val t = target.tasks.named(taskName).get()
          listOf(t.name, t.group.orEmpty(), t.description.orEmpty(), t::class.java.simpleName.removeSuffix("_Decorated"))
        }.getOrNull()
      }
  val properties =
    target.properties
      .filterKeys { key ->
        val lower = key.lowercase()
        if (sensitive.any { lower.contains(it) }) return@filterKeys false
        key in safeProps || key.startsWith("org.gradle.") || key.startsWith("kotlin.") || key.startsWith("android.")
      }.mapNotNull { (k, v) ->
        val text = if (k == "path") fullPath else v?.toString()?.take(160) ?: return@mapNotNull null
        if (text.contains('\n')) return@mapNotNull null
        k to text
      }.sortedBy { it.first }
      .take(40)

  return buildString {
    append("{\n")
    append("  \"buildName\": ${jsonEscape(buildName)},\n")
    append("  \"path\": ${jsonEscape(fullPath)},\n")
    append("  \"localPath\": ${jsonEscape(localPath)},\n")
    append("  \"name\": ${jsonEscape(target.name)},\n")
    append("  \"group\": ${jsonEscape(target.group.toString())},\n")
    append("  \"version\": ${jsonEscape(target.version.toString())},\n")
    append("  \"projectDir\": ${jsonEscape(projectDirRel.replace(File.separatorChar, '/'))},\n")
    append("  \"plugins\": [${plugins.joinToString(", ") { jsonEscape(it) }}],\n")
    append("  \"extensions\": [")
    append(extensions.joinToString(", ") { (n, t) -> "{\"name\": ${jsonEscape(n)}, \"type\": ${jsonEscape(t)}}" })
    append("],\n")
    append("  \"dependencies\": [")
    append(
      dependencies.joinToString(", ") { d ->
        "{\"configuration\": ${jsonEscape(d[0])}, \"kind\": ${jsonEscape(d[1])}, " +
          "\"group\": ${jsonEscape(d[2])}, \"name\": ${jsonEscape(d[3])}, " +
          "\"version\": ${jsonEscape(d[4])}, \"target\": ${jsonEscape(d[5])}}"
      },
    )
    append("],\n")
    append("  \"tasks\": [")
    append(
      tasks.joinToString(", ") { t ->
        "{\"name\": ${jsonEscape(t[0])}, \"group\": ${jsonEscape(t[1])}, " +
          "\"description\": ${jsonEscape(t[2])}, \"type\": ${jsonEscape(t[3])}}"
      },
    )
    append("],\n")
    append("  \"properties\": {")
    append(properties.joinToString(", ") { (k, v) -> "${jsonEscape(k)}: ${jsonEscape(v)}" })
    append("}\n")
    append("}\n")
  }
}

val reportTask =
  tasks.register<ReportToolBuildInfoTask>("reportProjectBuildInfo") {
    group = "reporting"
    description = "Self-reports this project's Gradle properties, plugins, extensions, dependencies, and tasks as JSON."
    outputFile.set(layout.buildDirectory.file("reports/build-info/project-report.json"))
    reportJson.set(provider { buildToolProjectJson(project) })
  }

val buildReportAttribute = Attribute.of("dev.fnc314.aijobtracker.build.report", String::class.java)

val reportElements =
  configurations.create("buildReportElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
    attributes.attribute(buildReportAttribute, "project-report-json")
  }

artifacts.add(reportElements.name, reportTask.flatMap { it.outputFile }) {
  builtBy(reportTask)
}
