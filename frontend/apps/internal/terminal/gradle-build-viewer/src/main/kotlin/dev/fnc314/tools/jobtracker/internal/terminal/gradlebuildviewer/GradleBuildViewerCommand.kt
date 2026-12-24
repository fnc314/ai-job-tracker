package dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.client.BuildReportClient
import dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.model.BuildReportIndex
import dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.ui.BuildViewerApp
import java.io.File

/**
 * CLI command for the Gradle Build Viewer terminal application.
 */
public class GradleBuildViewerCommand : CliktCommand(name = "gradle-build-viewer") {
  private val url: String? by option("--url", help = "Loopback HTTP URL serving workspace-report.json")
  private val filePath: String? by option("--file", help = "Local path to workspace-report.json")
  private val projectFilter: String by option("--project", help = "Initial project filter").default("")
  private val rootScope: String by option("--root", help = "Workspace-relative root directory to scope viewer").default("")
  private val summary: Boolean by option("--summary", help = "Print non-interactive summary and exit").flag()

  override fun run() {
    val client = BuildReportClient()
    val loader: () -> BuildReportIndex = {
      val report =
        when {
          !url.isNullOrBlank() -> client.fetchFromUrl(requireNotNull(url))
          !filePath.isNullOrBlank() -> client.loadFromFile(File(requireNotNull(filePath)))
          else -> client.loadFromFile(File("build/reports/build-info/workspace-report.json"))
        }
      BuildReportIndex(report, rootScope = rootScope)
    }

    val index = loader()
    val app = BuildViewerApp(reloader = loader)
    if (summary) {
      app.printSummary(index)
    } else {
      app.runInteractive(initialIndex = index, initialFilter = projectFilter)
    }
  }
}
