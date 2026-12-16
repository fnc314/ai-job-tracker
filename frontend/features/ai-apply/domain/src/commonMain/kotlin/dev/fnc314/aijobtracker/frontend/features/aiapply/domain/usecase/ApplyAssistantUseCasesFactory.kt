package dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase

import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.repository.ApplyAssistantRepository
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.impl.ConfirmApplicationSubmissionUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.impl.EvaluateJobPostingUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.impl.GenerateApplicationArtifactsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.impl.ObserveApplySessionUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.impl.ObserveArtifactJobUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.impl.RefineJobEvaluationWithAiUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.impl.ResetApplySessionUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.impl.SyncDraftedArtifactsUseCaseImpl

/** Creates an [ObserveApplySessionUseCase] backed by [repository]. */
public fun createObserveApplySessionUseCase(repository: ApplyAssistantRepository): ObserveApplySessionUseCase =
  ObserveApplySessionUseCaseImpl(repository)

/** Creates an [EvaluateJobPostingUseCase] backed by [repository]. */
public fun createEvaluateJobPostingUseCase(repository: ApplyAssistantRepository): EvaluateJobPostingUseCase =
  EvaluateJobPostingUseCaseImpl(repository)

/** Creates a [RefineJobEvaluationWithAiUseCase] backed by [repository]. */
public fun createRefineJobEvaluationWithAiUseCase(
  repository: ApplyAssistantRepository,
): RefineJobEvaluationWithAiUseCase = RefineJobEvaluationWithAiUseCaseImpl(repository)

/** Creates a [GenerateApplicationArtifactsUseCase] backed by [repository]. */
public fun createGenerateApplicationArtifactsUseCase(
  repository: ApplyAssistantRepository,
): GenerateApplicationArtifactsUseCase = GenerateApplicationArtifactsUseCaseImpl(repository)

/** Creates an [ObserveArtifactJobUseCase] backed by [repository]. */
public fun createObserveArtifactJobUseCase(repository: ApplyAssistantRepository): ObserveArtifactJobUseCase =
  ObserveArtifactJobUseCaseImpl(repository)

/** Creates a [SyncDraftedArtifactsUseCase] backed by [repository]. */
public fun createSyncDraftedArtifactsUseCase(repository: ApplyAssistantRepository): SyncDraftedArtifactsUseCase =
  SyncDraftedArtifactsUseCaseImpl(repository)

/** Creates a [ConfirmApplicationSubmissionUseCase] backed by [repository]. */
public fun createConfirmApplicationSubmissionUseCase(
  repository: ApplyAssistantRepository,
): ConfirmApplicationSubmissionUseCase = ConfirmApplicationSubmissionUseCaseImpl(repository)

/** Creates a [ResetApplySessionUseCase] backed by [repository]. */
public fun createResetApplySessionUseCase(repository: ApplyAssistantRepository): ResetApplySessionUseCase =
  ResetApplySessionUseCaseImpl(repository)
