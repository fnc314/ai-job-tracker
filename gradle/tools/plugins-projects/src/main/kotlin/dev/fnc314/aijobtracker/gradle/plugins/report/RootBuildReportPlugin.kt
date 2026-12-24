package dev.fnc314.aijobtracker.gradle.plugins.report

import com.sun.net.httpserver.HttpServer
import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets

/**
 * Root build-report aggregation plugin.
 *
 * Resolves `buildReportElements` across the root and included builds, registers
 * `:collectBuildReports`, `:serveBuildReport` (local loopback HTTP server), and
 * `:viewBuild` (launches `internal/apps/terminal/gradle-build-viewer` against the
 * local HTTP server).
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

    val collectTask =
      target.tasks.register("collectBuildReports", CollectBuildReportsTask::class.java) { task ->
        task.group = "reporting"
        task.description = "Collects self-reported JSON build metadata from all included builds into workspace-report.json."
        task.workspaceName.set(target.name)
        task.projectReportFiles.from(reportConfig)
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

    val viewerBin =
      target.layout.projectDirectory.file(
        "internal/apps/terminal/gradle-build-viewer/build/install/apps-terminal-gradle-build-viewer/bin/apps-terminal-gradle-build-viewer",
      )

    target.tasks.register("viewBuild", ViewBuildTask::class.java) { task ->
      task.group = "reporting"
      task.description = "Collects build reports, starts a local HTTP server, and launches the interactive gradle-build-viewer TUI."
      task.dependsOn(collectTask)
      runCatching {
        task.dependsOn(target.gradle.includedBuild("internal").task(":apps-terminal-gradle-build-viewer:installDist"))
      }
      task.reportFile.set(collectTask.flatMap { it.outputFile })
      task.viewerExecutable.set(viewerBin)
      task.port.set(
        target.providers
          .gradleProperty("buildReportPort")
          .map { it.toIntOrNull() ?: 0 }
          .orElse(0),
      )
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

/**
 * Gradle task that starts an ephemeral local loopback HTTP server, launches
 * `apps-terminal-gradle-build-viewer` pointed at it, and stops the server on exit.
 */
@DisableCachingByDefault(because = "Interactive terminal viewer launcher")
public abstract class ViewBuildTask : DefaultTask() {
  /**
   * Aggregated `workspace-report.json` file to serve.
   */
  @get:InputFile
  @get:PathSensitive(PathSensitivity.NONE)
  public abstract val reportFile: RegularFileProperty

  /**
   * Installed `apps-terminal-gradle-build-viewer` launcher script.
   */
  @get:InputFile
  @get:PathSensitive(PathSensitivity.NONE)
  public abstract val viewerExecutable: RegularFileProperty

  /**
   * Loopback TCP port (`0` selects an ephemeral port).
   */
  @get:Input
  public abstract val port: Property<Int>

  /**
   * Starts the local HTTP server, runs the TUI process with inherited stdio, and shuts down cleanly.
   */
  @TaskAction
  public fun launchViewer() {
    val server = startLoopbackReportServer(reportFile.get().asFile.readBytes(), port.get())
    val url = "http://127.0.0.1:${server.address.port}/api/build-report.json"
    try {
      val process =
        ProcessBuilder(viewerExecutable.get().asFile.absolutePath, "--url", url)
          .inheritIO()
          .start()
      val exitCode = process.waitFor()
      check(exitCode == 0) { "gradle-build-viewer exited with code $exitCode" }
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
