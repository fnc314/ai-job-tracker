package dev.fnc314.aijobtracker.frontend.features.documentsviewer.data.repository

import dev.fnc314.aijobtracker.frontend.core.data.source.NetworkDataSource
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.data.repository.impl.DocumentsViewerRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.repository.DocumentsViewerRepository

/**
 * Creates a [DocumentsViewerRepository] instance backed by [networkDataSource].
 *
 * @param networkDataSource Network data source for fetching document content.
 * @return A configured [DocumentsViewerRepository] instance.
 */
public fun createDocumentsViewerRepository(networkDataSource: NetworkDataSource): DocumentsViewerRepository =
  DocumentsViewerRepositoryImpl(
    networkDataSource = networkDataSource,
  )
