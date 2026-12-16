package dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.usecase

import dev.fnc314.aijobtracker.frontend.core.artifacts.model.ArtifactsRepository
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.repository.DocumentsViewerRepository
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.usecase.impl.LoadArtifactContentUseCaseImpl

/**
 * Creates a [LoadArtifactContentUseCase] instance backed by the given repositories.
 *
 * @param artifactsRepository Repository for resolving artifact metadata.
 * @param contentRepository Repository for fetching remote artifact content.
 * @return A configured [LoadArtifactContentUseCase] instance.
 */
public fun createLoadArtifactContentUseCase(
  artifactsRepository: ArtifactsRepository,
  contentRepository: DocumentsViewerRepository,
): LoadArtifactContentUseCase = LoadArtifactContentUseCaseImpl(
  artifactsRepository = artifactsRepository,
  contentRepository = contentRepository,
)
