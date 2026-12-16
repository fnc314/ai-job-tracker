package dev.fnc314.aijobtracker.frontend.features.documentsviewer.ui

import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.features_documents_viewer_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_documents_viewer_ui.generated.resources.artifact_previewer_route_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource

/**
 * Navigation destination route for the full-page artifact preview screen.
 */
@Serializable
public data class DocumentViewerRoute(
  /** Identifier of the job application owning the artifact. */
  public val applicationId: String,
  /** Identifier of the artifact to preview. */
  public val artifactId: String,
) : JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.artifact_previewer_route_title

  @Transient
  override val toolbarConfig: ToolbarConfig = ToolbarConfig.DetailWithCustomActions
}
