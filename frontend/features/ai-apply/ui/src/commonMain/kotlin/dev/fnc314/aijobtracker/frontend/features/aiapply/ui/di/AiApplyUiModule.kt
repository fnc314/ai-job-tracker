package dev.fnc314.aijobtracker.frontend.features.aiapply.ui.di

import dev.fnc314.aijobtracker.frontend.core.navigation.ApplicationId
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.aiapply.ui.AiApplyRoute
import dev.fnc314.aijobtracker.frontend.features.aiapply.ui.AiApplyScreen
import dev.fnc314.aijobtracker.frontend.features.aiapply.ui.ApplyAssistantViewModel
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.ui.DocumentViewerRoute
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.viewModel

/**
 * Koin module declaring UI layer dependencies and Navigation 3 entries for the AI Apply assistant.
 */
@OptIn(KoinExperimentalAPI::class)
public val aiApplyUiModule: Module = module {
  viewModel<ApplyAssistantViewModel>()
  navigation<AiApplyRoute> { route ->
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

/**
 * Aggregate Koin module uniting data, domain, and UI definitions for the AI Apply assistant feature.
 */
public val aiApplyFeatureModule: Module = module {
}
