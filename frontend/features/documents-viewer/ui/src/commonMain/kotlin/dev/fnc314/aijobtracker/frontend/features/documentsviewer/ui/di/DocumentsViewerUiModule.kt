package dev.fnc314.aijobtracker.frontend.features.documentsviewer.ui.di

import dev.fnc314.aijobtracker.frontend.features.documentsviewer.ui.DocumentViewerRoute
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.ui.DocumentViewerScreen
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

/**
 * Koin module declaring UI layer Navigation 3 entries for the artifact previewer feature.
 */
@OptIn(KoinExperimentalAPI::class)
public val documentsViewerUiModule: Module = module {
  navigation<DocumentViewerRoute> { route ->
    DocumentViewerScreen(
      applicationId = route.applicationId,
      artifactId = route.artifactId,
    )
  }
}

/**
 * Aggregate Koin module uniting data, domain, and UI definitions for the artifact previewer feature.
 */
public val documentsViewerFeatureModule: Module = module {
}
