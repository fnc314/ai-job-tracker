package dev.fnc314.aijobtracker.frontend.features.aiapply.ui

import androidx.navigation3.runtime.EntryProviderScope
import dev.fnc314.aijobtracker.frontend.core.navigation.ApplicationId
import dev.fnc314.aijobtracker.frontend.core.navigation.FeatureEntryRegistry
import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarRegistrar
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarRegistry
import dev.fnc314.aijobtracker.frontend.core.navigation.TopBarActions
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.ui.DocumentViewerRoute
import dev.fnc314.aijobtracker.frontend.features_ai_apply_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_ai_apply_ui.generated.resources.apply_assistant_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import androidx.navigation3.runtime.NavKey as PlatformNavKey

/**
 * Navigation destination route for the AI Apply assistant feature.
 *
 * @property initialUrl Posting URL used to prefill a scrape-to-apply handoff.
 * @property initialCompany Employer name used to prefill the Apply form.
 * @property initialRole Posting title used to prefill the Apply form.
 * @property initialDescription Posting description used to prefill the Apply form.
 */
@Serializable
public data class AiApplyRoute(
  public val initialUrl: String = "",
  public val initialCompany: String = "",
  public val initialRole: String = "",
  public val initialDescription: String = "",
) : JobApplicationsTrackerNavKey {
  @Transient
  override val titleRes: StringResource = Res.string.apply_assistant_title

  @Transient
  override val topBarActions: TopBarActions = TopBarActions.TopLevel
}

/**
 * Navigation entry registry providing routes for the AI Apply assistant feature.
 */
public class AiApplyEntryRegistry :
  FeatureEntryRegistry,
  ToolbarRegistrar {
  override fun invoke(registry: ToolbarRegistry) {
    registry.register(
      AiApplyRoute::class,
      ToolbarConfig(
        title = { dest -> stringResource(dest.titleRes) },
        showBackButton = false,
        showSettingsIcon = true,
        showNavigationChrome = true,
      ),
    )
  }

  override operator fun invoke(scope: EntryProviderScope<PlatformNavKey>) {
    scope.entry<AiApplyRoute> { route ->
      val navigator = LocalAppNavigator.current
      AiApplyScreen(
        initialUrl = route.initialUrl,
        initialCompany = route.initialCompany,
        initialRole = route.initialRole,
        initialDescription = route.initialDescription,
        onOpenApplication = { id ->
          navigator.navigateToApplicationDetails(ApplicationId(id))
        },
        onPreviewArtifact = { appId, artifactId ->
          navigator.navigate(DocumentViewerRoute(applicationId = appId, artifactId = artifactId))
        },
      )
    }
  }
}
