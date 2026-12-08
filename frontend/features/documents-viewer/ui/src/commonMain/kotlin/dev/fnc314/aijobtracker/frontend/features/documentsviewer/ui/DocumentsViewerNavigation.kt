package dev.fnc314.aijobtracker.frontend.features.documentsviewer.ui

import androidx.navigation3.runtime.EntryProviderScope
import dev.fnc314.aijobtracker.frontend.core.navigation.FeatureEntryRegistry
import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarRegistrar
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarRegistry
import dev.fnc314.aijobtracker.frontend.core.navigation.TopBarActions
import dev.fnc314.aijobtracker.frontend.features_documents_viewer_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_documents_viewer_ui.generated.resources.artifact_previewer_route_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import androidx.navigation3.runtime.NavKey as PlatformNavKey

/**
 * Navigation destination route for the full-page artifact preview screen.
 */
@Serializable
public data class DocumentViewerRoute(val applicationId: String, val artifactId: String) :
  JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.artifact_previewer_route_title

  @Transient
  override val topBarActions: TopBarActions = TopBarActions.DetailWithCustomActions
}

/**
 * Navigation entry registry providing routes for the artifact previewer feature.
 */
public class DocumentsViewerEntryRegistry :
  FeatureEntryRegistry,
  ToolbarRegistrar {
  override fun invoke(registry: ToolbarRegistry) {
    registry.register(
      DocumentViewerRoute::class,
      ToolbarConfig(
        title = { dest -> stringResource(dest.titleRes) },
        showBackButton = true,
        supportsCustomActions = true,
      ),
    )
  }

  override operator fun invoke(scope: EntryProviderScope<PlatformNavKey>) {
    scope.entry<DocumentViewerRoute> { route ->
      DocumentViewerScreen(
        applicationId = route.applicationId,
        artifactId = route.artifactId,
      )
    }
  }
}
