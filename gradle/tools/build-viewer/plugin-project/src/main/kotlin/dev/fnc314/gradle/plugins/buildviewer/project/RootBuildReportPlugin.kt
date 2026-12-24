package dev.fnc314.gradle.plugins.buildviewer.project

import com.sun.net.httpserver.HttpServer
import dev.fnc314.gradle.plugins.buildviewer.model.IncludedBuildInfo
import dev.fnc314.gradle.plugins.buildviewer.model.ProjectBuildReport
import dev.fnc314.gradle.plugins.buildviewer.model.WorkspaceBuildReport
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets

/**
 * Consumer-agnostic root build-report aggregation plugin.
 *
 * Resolves `buildReportElements` across the root and included builds, registers
 * `:collectBuildReports` (merging project reports and `included-builds.json` topology
 * into `workspace-report.json`), and `:serveBuildReport` (local loopback HTTP server).
 */
public class RootBuildReportPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    val reportConfig =
      target.configurations.create(ProjectBuildReportPlugin.BUILD_REPORT_CONFIGURATION) { config ->
        config.isCanBeConsumed = false
        config.isCanBeResolved = true
        config.isTransitive = false
        config.attributes.attribute(
          ProjectBuildReportPlugin.BUILD_REPORT_ATTRIBUTE,
          ProjectBuildReportPlugin.BUILD_REPORT_ATTRIBUTE_VALUE,
        )
      }

    val workspaceReportFile = target.layout.buildDirectory.file("reports/build-info/workspace-report.json")
    val topologyFile = target.layout.buildDirectory.file("reports/build-info/included-builds.json")

    val rootFilterProp =
      target.providers
        .gradleProperty("buildReportRoot")
        .orElse("")

    val collectTask =
      target.tasks.register("collectBuildReports", CollectBuildReportsTask::class.java) { task ->
        task.group = "reporting"
        task.description = "Collects self-reported JSON build metadata from included builds into workspace-report.json."
        task.workspaceName.set(target.name)
        task.projectReportFiles.from(reportConfig)
        task.topologyFile.set(topologyFile)
        task.rootFilter.set(rootFilterProp)
        task.outputFile.set(workspaceReportFile)
      }

    val portProp =
      target.providers
        .gradleProperty("buildReportPort")
        .map { it.toIntOrNull() ?: DEFAULT_PORT }
        .orElse(DEFAULT_PORT)

    target.tasks.register("serveBuildReport", ServeBuildReportTask::class.java) { task ->
      task.group = "reporting"
      task.description = "Serves workspace-report.json on a local loopback HTTP server (127.0.0.1)."
      task.dependsOn(collectTask)
      task.reportFile.set(collectTask.flatMap { it.outputFile })
      task.port.set(portProp)
    }
  }

  /**
   * Constants for [RootBuildReportPlugin].
   */
  public companion object {
    /** Default loopback HTTP server port for `:serveBuildReport`. */
    public const val DEFAULT_PORT: Int = 8787
  }
}

/**
 * Aggregates per-project `project-report.json` files and `included-builds.json` topology
 * into a single `workspace-report.json` consumable by any downstream viewer or tool.
 */
@DisableCachingByDefault(because = "Aggregates live workspace build reports into a single JSON file")
public abstract class CollectBuildReportsTask : DefaultTask() {
  /**
   * Workspace root project name.
   */
  @get:Input
  public abstract val workspaceName: Property<String>

  /**
   * Per-project JSON report files resolved from `buildReport`.
   */
  @get:InputFiles
  @get:PathSensitive(PathSensitivity.RELATIVE)
  public abstract val projectReportFiles: ConfigurableFileCollection

  /**
   * Optional `included-builds.json` topology file produced by `BuildViewerSettingsPlugin`.
   */
  @get:Optional
  @get:InputFile
  @get:PathSensitive(PathSensitivity.NONE)
  public abstract val topologyFile: RegularFileProperty

  /**
   * Optional workspace-relative directory prefix (`-PbuildReportRoot=...`) to narrow collected projects.
   */
  @get:Input
  public abstract val rootFilter: Property<String>

  /**
   * Aggregated workspace JSON output file.
   */
  @get:OutputFile
  public abstract val outputFile: RegularFileProperty

  /**
   * Merges all resolved project JSON reports into [outputFile].
   */
  @TaskAction
  public fun collectReports() {
    val json = Json {
      ignoreUnknownKeys = true
      prettyPrint = true
    }

    val includedBuilds: List<IncludedBuildInfo> =
      topologyFile.orNull?.asFile
        ?.takeIf { it.isFile }
        ?.let { file ->
          runCatching { json.decodeFromString<List<IncludedBuildInfo>>(file.readText()) }.getOrDefault(emptyList())
        }.orEmpty()

    val normalizedRoot = rootFilter.get().trim().trim('/')
    val allProjects =
      projectReportFiles.files
        .filter { it.isFile }
        .sortedBy { it.absolutePath }
        .mapNotNull { file ->
          val text = file.readText().trim()
          if (text.isEmpty()) null else json.decodeFromString<ProjectBuildReport>(text)
        }.filter { project ->
          if (normalizedRoot.isEmpty() || normalizedRoot == ".") {
            true
          } else {
            val dir = project.projectDir.trim('/')
            dir == normalizedRoot || dir.startsWith("$normalizedRoot/")
          }
        }.sortedWith(compareBy({ it.buildName }, { it.path }))

    val workspaceReport =
      WorkspaceBuildReport(
        workspaceName = workspaceName.get(),
        projectCount = allProjects.size,
        includedBuilds = includedBuilds,
        projects = allProjects,
      )

    val target = outputFile.get().asFile
    target.parentFile?.mkdirs()
    target.writeText(json.encodeToString(workspaceReport))
    logger.lifecycle("Collected ${allProjects.size} project build reports into ${target.absolutePath}")
  }
}

/**
 * Gradle task that serves `workspace-report.json` over HTTP on `127.0.0.1`.
 */
@DisableCachingByDefault(because = "Long-running local HTTP server task")
public abstract class ServeBuildReportTask : DefaultTask() {
  /**
   * Aggregated `workspace-report.json` file to serve.
   */
  @get:InputFile
  @get:PathSensitive(PathSensitivity.NONE)
  public abstract val reportFile: RegularFileProperty

  /**
   * Loopback TCP port (`0` selects an ephemeral port).
   */
  @get:Input
  public abstract val port: Property<Int>

  /**
   * Starts the loopback HTTP server and blocks until interrupted.
   */
  @TaskAction
  public fun serve() {
    val server = startLoopbackReportServer(reportFile.get().asFile.readBytes(), port.get())
    val boundPort = server.address.port
    logger.lifecycle("Serving build report at http://127.0.0.1:$boundPort/api/build-report.json (Ctrl+C to stop)")
    try {
      Thread.sleep(Long.MAX_VALUE)
    } catch (_: InterruptedException) {
      Thread.currentThread().interrupt()
    } finally {
      server.stop(0)
    }
  }
}

internal fun startLoopbackReportServer(
  payload: ByteArray,
  port: Int,
): HttpServer {
  val server = HttpServer.create(InetSocketAddress("127.0.0.1", port), 0)
  server.createContext("/api/build-report.json") { exchange ->
    exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
    exchange.sendResponseHeaders(200, payload.size.toLong())
    exchange.responseBody.use { it.write(payload) }
  }
  server.createContext("/health") { exchange ->
    val ok = "ok".toByteArray(StandardCharsets.UTF_8)
    exchange.responseHeaders.add("Content-Type", "text/plain; charset=utf-8")
    exchange.sendResponseHeaders(200, ok.size.toLong())
    exchange.responseBody.use { it.write(ok) }
  }
  server.start()
  return server
}
