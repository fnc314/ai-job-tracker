package dev.fnc314.gradle.plugins.buildviewer.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Round-trip serialization tests for [WorkspaceBuildReport] and [IncludedBuildInfo].
 */
public class BuildViewerModelsTest {
  @Test
  public fun serializesAndDeserializesWorkspaceReportWithIncludedBuilds() {
    val report =
      WorkspaceBuildReport(
        workspaceName = "ai-job-tracker",
        projectCount = 1,
        includedBuilds =
          listOf(
            IncludedBuildInfo(
              name = "plugins-projects",
              dir = "gradle/tools/plugins-projects",
              officialPath = ":plugins-projects",
            ),
          ),
        projects =
          listOf(
            ProjectBuildReport(
              buildName = "plugins-projects",
              path = ":plugins-projects",
              localPath = ":",
              name = "plugins-projects",
              group = "dev.fnc314.ai-job-tracker.gradle.tools",
              version = "6.1.1",
              projectDir = "gradle/tools/plugins-projects",
            ),
          ),
      )

    val encoded = Json.encodeToString(report)
    val decoded = Json.decodeFromString<WorkspaceBuildReport>(encoded)
    assertEquals(report, decoded)
  }
}
