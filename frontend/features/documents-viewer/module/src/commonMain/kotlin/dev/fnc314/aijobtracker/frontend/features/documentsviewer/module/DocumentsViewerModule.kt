package dev.fnc314.aijobtracker.frontend.features.documentsviewer.module

import dev.fnc314.aijobtracker.frontend.features.documentsviewer.data.repository.createDocumentsViewerRepository
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.usecase.createLoadArtifactContentUseCase
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.ui.DocumentViewerRoute
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.ui.DocumentViewerScreen
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

/**
 * Top-level Koin dependency injection module assembling the artifact-previewer feature.
 */
@OptIn(KoinExperimentalAPI::class)
public val documentsViewerModule: Module = module {
  single { createDocumentsViewerRepository(networkDataSource = get()) }
  factory {
    createLoadArtifactContentUseCase(
      artifactsRepository = get(),
      contentRepository = get(),
    )
  }
  navigation<DocumentViewerRoute> { route ->
    DocumentViewerScreen(
      applicationId = route.applicationId,
      artifactId = route.artifactId,
      loadContent = koinInject(),
      artifactsRepo = koinInject(),
    )
  }
}
