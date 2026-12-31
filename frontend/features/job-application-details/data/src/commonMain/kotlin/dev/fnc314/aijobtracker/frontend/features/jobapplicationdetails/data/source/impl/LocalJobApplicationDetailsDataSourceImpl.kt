package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifact
import dev.fnc314.aijobtracker.frontend.core.data.database.DatabaseHolder
import dev.fnc314.aijobtracker.frontend.core.data.database.JobApplicationMapper
import dev.fnc314.aijobtracker.frontend.core.data.database.dao.JobApplicationDao
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.source.LocalDataSource
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.LocalJobApplicationDetailsDataSource

/**
 * Default [LocalJobApplicationDetailsDataSource] backed by [DatabaseHolder] and in-memory caches.
 */
internal class LocalJobApplicationDetailsDataSourceImpl(private val databaseHolder: DatabaseHolder) :
  LocalJobApplicationDetailsDataSource {
  private val applicationCache = mutableMapOf<String, JobApplication>()
  private val companyCache = mutableListOf<Company>()
  private val artifactsCache = mutableMapOf<String, List<TrackerArtifact>>()

  private val dao: JobApplicationDao?
    get() = databaseHolder.dao

  override suspend fun getJobApplication(id: String): JobApplication? {
    val dbDao = dao
    if (dbDao != null) {
      val entity = runCatching { dbDao.getByIdOrUuid(id) }
        .onFailure { AppLogger.e(TAG, it) { "DAO getByIdOrUuid failed id=$id" } }
        .getOrNull()
      if (entity != null) {
        AppLogger.d(TAG) { "getJobApplication hit DB id=$id" }
        return JobApplicationMapper.toDomain(entity)
      }
    }
    return applicationCache[id].also {
      AppLogger.d(TAG) {
        "getJobApplication cache ${if (it != null) {
          "hit"
        } else {
          "miss"
        }} id=$id"
      }
    }
  }

  override suspend fun saveJobApplication(application: JobApplication) {
    applicationCache[application.id] = application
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

  override suspend fun getCompanies(): List<Company> = companyCache.toList()

  override suspend fun saveCompanies(companies: List<Company>) {
    companyCache.clear()
    companyCache.addAll(companies)
  }

  override suspend fun getArtifacts(applicationId: String): List<TrackerArtifact>? = artifactsCache[applicationId]

  override suspend fun saveArtifacts(applicationId: String, artifacts: List<TrackerArtifact>) {
    artifactsCache[applicationId] = artifacts
    AppLogger.d(TAG) { "saveArtifacts applicationId=$applicationId count=${artifacts.size}" }
  }

  private companion object {
    private const val TAG = "LocalJobAppDetailsDS"
  }
}
