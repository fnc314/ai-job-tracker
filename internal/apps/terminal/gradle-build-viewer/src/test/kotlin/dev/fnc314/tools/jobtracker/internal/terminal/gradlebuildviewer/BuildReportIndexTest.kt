package dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer

import com.sun.net.httpserver.HttpServer
import dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.client.BuildReportClient
import dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.model.BuildReportIndex
import dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.model.ProjectBuildReport
import dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.model.ReportedDependency
import dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.model.WorkspaceBuildReport
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Unit tests for [BuildReportIndex] and [BuildReportClient].
 */
internal class BuildReportIndexTest {
  @Test
  internal fun computesIncomingDependenciesAndFiltersProjects() {
    val core =
      ProjectBuildReport(
        buildName = "ai-job-tracker_frontend",
        path = ":core:data",
        name = "data",
        group = "dev.fnc314.aijobtracker.core.data",
        version = "6.1.1",
      )
    val app =
      ProjectBuildReport(
        buildName = "ai-job-tracker_frontend",
        path = ":apps:android",
        name = "android",
        group = "dev.fnc314.aijobtracker.apps.android",
        version = "6.1.1",
        dependencies = listOf(
          ReportedDependency(
            configuration = "implementation",
            kind = "project",
            target = ":core:data",
          ),
        ),
      )

    val index = BuildReportIndex(WorkspaceBuildReport("ai-job-tracker", 2, listOf(core, app)))
    val incoming = index.incomingDependenciesOf(core)
    assertEquals(1, incoming.size)
    assertEquals("ai-job-tracker_frontend:apps:android", incoming.first().fromQualifiedId)
    assertEquals(1, index.filterProjects("android").size)
  }

  @Test
  internal fun fetchesWorkspaceReportOverLoopbackHttp() {
    val json =
      """{"workspaceName":"ai-job-tracker","projectCount":1,""" +
        """"projects":[{"buildName":"root","path":":","name":"ai-job-tracker"}]}"""
    val bytes = json.toByteArray(StandardCharsets.UTF_8)
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/api/build-report.json") { exchange ->
      exchange.sendResponseHeaders(200, bytes.size.toLong())
      exchange.responseBody.use { it.write(bytes) }
    }
    server.start()
    try {
      val report = BuildReportClient().fetchFromUrl("http://127.0.0.1:${server.address.port}/api/build-report.json")
      assertEquals("ai-job-tracker", report.workspaceName)
      assertEquals(1, report.projects.size)
    } finally {
      server.stop(0)
    }
  }
}
