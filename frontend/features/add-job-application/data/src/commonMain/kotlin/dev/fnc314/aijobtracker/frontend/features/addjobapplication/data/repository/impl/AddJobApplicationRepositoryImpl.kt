package dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.repository.impl

import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEvent
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.source.LocalAddJobApplicationDataSource
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.source.RemoteAddJobApplicationDataSource
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.domain.repository.AddJobApplicationRepository
import kotlinx.coroutines.CancellationException

/** Default [AddJobApplicationRepository] implementation coordinating remote writes and local caching. */
internal class AddJobApplicationRepositoryImpl(
  private val remoteDataSource: RemoteAddJobApplicationDataSource,
  private val localDataSource: LocalAddJobApplicationDataSource,
) : AddJobApplicationRepository {

  override suspend fun saveJobApplication(application: JobApplication): String {
    val id = remoteDataSource.saveJobApplication(application)
    try {
      localDataSource.saveJobApplication(application)
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      // Best-effort cache write.
    }
    return id
  }

  override suspend fun recordEvent(event: TrackerEvent): String {
    val id = remoteDataSource.recordEvent(event)
    try {
      localDataSource.recordEvent(event)
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      // Best-effort cache write.
    }
    return id
  }
}
