package dev.fnc314.aijobtracker.frontend.features.aiapply.domain.di

import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.ConfirmApplicationSubmissionUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.EvaluateJobPostingUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.GenerateApplicationArtifactsUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.ObserveApplySessionUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.ObserveArtifactJobUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.RefineJobEvaluationWithAiUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.ResetApplySessionUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.SyncDraftedArtifactsUseCase
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.impl.ConfirmApplicationSubmissionUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.impl.EvaluateJobPostingUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.impl.GenerateApplicationArtifactsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.impl.ObserveApplySessionUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.impl.ObserveArtifactJobUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.impl.RefineJobEvaluationWithAiUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.impl.ResetApplySessionUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.aiapply.domain.usecase.impl.SyncDraftedArtifactsUseCaseImpl
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.factory

/**
 * Koin module declaring domain use case bindings for the AI Apply assistant feature.
 */
public val aiApplyDomainModule: Module = module {
  factory<ObserveApplySessionUseCaseImpl>() bind ObserveApplySessionUseCase::class
  factory<EvaluateJobPostingUseCaseImpl>() bind EvaluateJobPostingUseCase::class
  factory<RefineJobEvaluationWithAiUseCaseImpl>() bind RefineJobEvaluationWithAiUseCase::class
  factory<GenerateApplicationArtifactsUseCaseImpl>() bind GenerateApplicationArtifactsUseCase::class
  factory<ObserveArtifactJobUseCaseImpl>() bind ObserveArtifactJobUseCase::class
  factory<SyncDraftedArtifactsUseCaseImpl>() bind SyncDraftedArtifactsUseCase::class
  factory<ConfirmApplicationSubmissionUseCaseImpl>() bind ConfirmApplicationSubmissionUseCase::class
  factory<ResetApplySessionUseCaseImpl>() bind ResetApplySessionUseCase::class
}
