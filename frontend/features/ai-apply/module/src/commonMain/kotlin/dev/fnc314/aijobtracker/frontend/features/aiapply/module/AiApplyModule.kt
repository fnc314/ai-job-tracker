package dev.fnc314.aijobtracker.frontend.features.aiapply.module

import dev.fnc314.aijobtracker.frontend.core.artifacts.model.ArtifactsRepository
import dev.fnc314.aijobtracker.frontend.core.navigation.ApplicationId
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.aiapply.data.repository.createApplyAssistantRepository
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.repository.ApplyAssistantRepository
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.ConfirmApplicationSubmissionUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.EvaluateJobPostingUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.GenerateApplicationArtifactsUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.ObserveApplySessionUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.ObserveArtifactJobUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.RefineJobEvaluationWithAiUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.ResetApplySessionUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.SyncDraftedArtifactsUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.createConfirmApplicationSubmissionUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.createEvaluateJobPostingUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.createGenerateApplicationArtifactsUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.createObserveApplySessionUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.createObserveArtifactJobUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.createRefineJobEvaluationWithAiUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.createResetApplySessionUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.createSyncDraftedArtifactsUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.ui.AiApplyRoute
import dev.fnc314.aijobtracker.frontend.features.aiapply.ui.AiApplyScreen
import dev.fnc314.aijobtracker.frontend.features.aiapply.ui.ApplyAssistantViewModel
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.ui.DocumentViewerRoute
import org.koin.compose.getKoin
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.viewModel

/**
 * Top-level Koin dependency injection module assembling the ai-apply feature.
 */
@OptIn(KoinExperimentalAPI::class)
public val aiApplyModule: Module = module {
  single<ApplyAssistantRepository> { createApplyAssistantRepository(get(), get(), get()) }

  factory<ObserveApplySessionUseCase> { createObserveApplySessionUseCase(get()) }
  factory<EvaluateJobPostingUseCase> { createEvaluateJobPostingUseCase(get()) }
  factory<RefineJobEvaluationWithAiUseCase> { createRefineJobEvaluationWithAiUseCase(get()) }
  factory<GenerateApplicationArtifactsUseCase> { createGenerateApplicationArtifactsUseCase(get()) }
  factory<ObserveArtifactJobUseCase> { createObserveArtifactJobUseCase(get()) }
  factory<SyncDraftedArtifactsUseCase> { createSyncDraftedArtifactsUseCase(get()) }
  factory<ConfirmApplicationSubmissionUseCase> { createConfirmApplicationSubmissionUseCase(get()) }
  factory<ResetApplySessionUseCase> { createResetApplySessionUseCase(get()) }

  viewModel<ApplyAssistantViewModel>()

  navigation<AiApplyRoute> { route ->
    val navigator = LocalAppNavigator.current
    val koin = getKoin()
    AiApplyScreen(
      applyViewModel = koinViewModel(),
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
      artifactsRepository = koin.getOrNull<ArtifactsRepository>(),
    )
  }
}
