package dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.data.database.DatabaseHolder
import dev.fnc314.aijobtracker.frontend.core.data.database.JobApplicationMapper
import dev.fnc314.aijobtracker.frontend.core.data.database.dao.JobApplicationDao
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEvent
import dev.fnc314.aijobtracker.frontend.core.data.source.LocalDataSource
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.source.LocalAddJobApplicationDataSource

@Suppress("UnusedPrivateProperty")
internal class LocalAddJobApplicationDataSourceImpl(
  private val databaseHolder: DatabaseHolder? = null,
  private val localDataSource: LocalDataSource? = null,
) : LocalAddJobApplicationDataSource {
  private val applications = mutableListOf<JobApplication>()
  private val events = mutableListOf<TrackerEvent>()

  private val dao: JobApplicationDao?
    get() = databaseHolder?.dao

  override suspend fun saveJobApplication(application: JobApplication) {
    applications.add(application)
    val dbDao = dao
    if (dbDao != null) {
      runCatching {
        dbDao.insert(JobApplicationMapper.toEntity(application))
      }.onFailure {
        AppLogger.e(TAG, it) { "DAO insert failed id=${application.id}" }
      }
    }
    AppLogger.d(TAG) { "saveJobApplication id=${application.id}" }
  }

  override suspend fun recordEvent(event: TrackerEvent) {
    events.add(event)
    AppLogger.d(TAG) { "recordEvent id=${event.id} type=${event.type}" }
  }

  private companion object {
    const val TAG = "LocalAddJobAppDS"
  }
}
