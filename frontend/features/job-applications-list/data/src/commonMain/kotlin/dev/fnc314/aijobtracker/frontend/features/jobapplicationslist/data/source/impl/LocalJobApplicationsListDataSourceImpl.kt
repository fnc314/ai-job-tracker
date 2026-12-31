package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.data.database.DatabaseHolder
import dev.fnc314.aijobtracker.frontend.core.data.database.JobApplicationMapper
import dev.fnc314.aijobtracker.frontend.core.data.database.dao.JobApplicationDao
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.LocalJobApplicationsListDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/**
 * Default [LocalJobApplicationsListDataSource] backed by [DatabaseHolder] with an in-memory fallback flow.
 */
internal class LocalJobApplicationsListDataSourceImpl(private val databaseHolder: DatabaseHolder) :
  LocalJobApplicationsListDataSource {
  private val memoryCache = MutableStateFlow<List<JobApplication>>(emptyList())

  private val dao: JobApplicationDao?
    get() = databaseHolder.dao

  override suspend fun getJobApplications(): List<JobApplication> {
    val dbDao = dao
    if (dbDao != null) {
      val entities = runCatching { dbDao.getAll() }
        .onFailure {
          if (it is CancellationException) {
            throw it
          }
          AppLogger.e(TAG, it) { "DAO getAll failed" }
        }
        .getOrNull()
      if (!entities.isNullOrEmpty()) {
        return JobApplicationMapper.toDomainList(entities).also {
          AppLogger.d(TAG) { "getJobApplications hit DB count=${it.size}" }
        }
      }
    }
    return memoryCache.value.toList().also {
      AppLogger.d(TAG) { "getJobApplications cache count=${it.size}" }
    }
  }

  override fun observeJobApplications(): Flow<List<JobApplication>> {
    val dbDao = dao
    return if (dbDao != null) {
      dbDao.observeAll().map { entities -> JobApplicationMapper.toDomainList(entities) }
    } else {
      memoryCache.asStateFlow()
    }
  }

  override suspend fun saveJobApplications(applications: List<JobApplication>) {
    memoryCache.value = applications.toList()
    val dbDao = dao
    if (dbDao != null) {
      runCatching {
        dbDao.insertAll(JobApplicationMapper.toEntityList(applications))
      }.onFailure {
        if (it is CancellationException) {
          throw it
        }
        AppLogger.e(TAG, it) { "DAO insertAll failed count=${applications.size}" }
      }
    }
    AppLogger.d(TAG) { "saveJobApplications count=${applications.size}" }
  }

  override suspend fun clearAndSaveJobApplications(applications: List<JobApplication>) {
    memoryCache.value = applications.toList()
    val dbDao = dao
    if (dbDao != null) {
      runCatching {
        dbDao.deleteAll()
        dbDao.insertAll(JobApplicationMapper.toEntityList(applications))
      }.onFailure {
        if (it is CancellationException) {
          throw it
        }
        AppLogger.e(TAG, it) { "DAO clearAndSave failed count=${applications.size}" }
      }
    }
    AppLogger.d(TAG) { "clearAndSaveJobApplications count=${applications.size}" }
  }

  private companion object {
    private const val TAG = "LocalJobAppsListDS"
  }
}
