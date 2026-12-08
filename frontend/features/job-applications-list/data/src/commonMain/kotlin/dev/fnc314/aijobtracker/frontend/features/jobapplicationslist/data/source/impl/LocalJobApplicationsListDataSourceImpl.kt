package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.data.database.DatabaseHolder
import dev.fnc314.aijobtracker.frontend.core.data.database.JobApplicationMapper
import dev.fnc314.aijobtracker.frontend.core.data.database.dao.JobApplicationDao
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.source.LocalDataSource
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.LocalJobApplicationsListDataSource

internal class LocalJobApplicationsListDataSourceImpl(
  private val databaseHolder: DatabaseHolder? = null,
  private val localDataSource: LocalDataSource? = null,
) : LocalJobApplicationsListDataSource {
  private val memoryCache = mutableListOf<JobApplication>()

  private val dao: JobApplicationDao?
    get() = databaseHolder?.dao

  override suspend fun getJobApplications(): List<JobApplication> {
    val dbDao = dao
    if (dbDao != null) {
      val entities = runCatching { dbDao.getAll() }
        .onFailure { AppLogger.e(TAG, it) { "DAO getAll failed" } }
        .getOrNull()
      if (!entities.isNullOrEmpty()) {
        return JobApplicationMapper.toDomainList(entities).also {
          AppLogger.d(TAG) { "getJobApplications hit DB count=${it.size}" }
        }
      }
    }
    return memoryCache.toList().also {
      AppLogger.d(TAG) { "getJobApplications cache count=${it.size}" }
    }
  }

  override suspend fun saveJobApplications(applications: List<JobApplication>) {
    memoryCache.clear()
    memoryCache.addAll(applications)
    val dbDao = dao
    if (dbDao != null) {
      runCatching {
        dbDao.insertAll(JobApplicationMapper.toEntityList(applications))
      }.onFailure {
        AppLogger.e(TAG, it) { "DAO insertAll failed count=${applications.size}" }
      }
    }
    AppLogger.d(TAG) { "saveJobApplications count=${applications.size}" }
  }

  override suspend fun clearAndSaveJobApplications(applications: List<JobApplication>) {
    memoryCache.clear()
    memoryCache.addAll(applications)
    val dbDao = dao
    if (dbDao != null) {
      runCatching {
        dbDao.deleteAll()
        dbDao.insertAll(JobApplicationMapper.toEntityList(applications))
      }.onFailure {
        AppLogger.e(TAG, it) { "DAO clearAndSave failed count=${applications.size}" }
      }
    }
    AppLogger.d(TAG) { "clearAndSaveJobApplications count=${applications.size}" }
  }

  private companion object {
    const val TAG = "LocalJobAppsListDS"
  }
}
