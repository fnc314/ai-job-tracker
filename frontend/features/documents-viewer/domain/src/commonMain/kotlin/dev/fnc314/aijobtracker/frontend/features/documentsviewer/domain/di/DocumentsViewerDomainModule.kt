package dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.di

import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.usecase.LoadArtifactContentUseCase
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.usecase.impl.LoadArtifactContentUseCaseImpl
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.factory

/**
 * Koin module declaring domain layer dependencies for the artifact previewer feature.
 */
public val documentsViewerDomainModule: Module = module {
  factory<LoadArtifactContentUseCaseImpl>() bind LoadArtifactContentUseCase::class
}
