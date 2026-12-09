package dev.fnc314.aijobtracker.frontend.features.documentsviewer.data.di

import dev.fnc314.aijobtracker.frontend.features.documentsviewer.data.repository.impl.DocumentsViewerRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.repository.DocumentsViewerRepository
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/**
 * Koin module declaring data layer dependencies for the artifact previewer feature.
 */
public val documentsViewerDataModule: Module = module {
  single<DocumentsViewerRepositoryImpl>() bind DocumentsViewerRepository::class
}
