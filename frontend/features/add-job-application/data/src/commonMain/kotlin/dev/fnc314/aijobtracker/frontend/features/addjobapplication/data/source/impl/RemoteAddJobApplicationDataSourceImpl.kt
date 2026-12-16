package dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEvent
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.source.RemoteAddJobApplicationDataSource

/** Remote implementation of [RemoteAddJobApplicationDataSource]. */
internal class RemoteAddJobApplicationDataSourceImpl(private val remoteDataSource: RemoteDataSource) :
  RemoteAddJobApplicationDataSource {
  override suspend fun saveJobApplication(application: JobApplication): String = application.id.also {
    AppLogger.d(TAG) { "saveJobApplication id=$it source=${remoteDataSource::class.simpleName}" }
  }

  override suspend fun recordEvent(event: TrackerEvent): String = event.id.also {
    AppLogger.d(TAG) { "recordEvent id=$it type=${event.type}" }
  }

  private companion object {
    private const val TAG = "RemoteAddJobAppDS"
  }
}
