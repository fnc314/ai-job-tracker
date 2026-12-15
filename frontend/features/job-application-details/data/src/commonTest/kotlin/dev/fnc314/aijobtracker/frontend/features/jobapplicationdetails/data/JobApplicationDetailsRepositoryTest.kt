package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data

import dev.fnc314.aijobtracker.frontend.core.artifacts.model.TrackerArtifact
import dev.fnc314.aijobtracker.frontend.core.data.cache.CacheFreshnessTracker
import dev.fnc314.aijobtracker.frontend.core.data.factory.Factory
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus
import dev.fnc314.aijobtracker.frontend.core.data.settings.SettingsStorage
import dev.fnc314.aijobtracker.frontend.core.data.source.DataResult
import dev.fnc314.aijobtracker.frontend.core.data.source.MapRemoteRecord
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteRecord
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.repository.impl.JobApplicationDetailsRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.LocalJobApplicationDetailsDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.NetworkJobApplicationDetailsDataSource
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.impl.RemoteJobApplicationDetailsDataSourceImpl
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

internal class JobApplicationDetailsRepositoryTest {

  private class InMemorySettingsStorage : SettingsStorage {
    private val map = mutableMapOf<String, String>()
    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String) {
      map[key] = value
    }
  }

  private class MutableClock(var current: Instant = Instant.parse("2026-12-08T12:00:00Z")) : Clock {
    override fun now(): Instant = current
  }

  internal class FakeRemoteDataSource : RemoteDataSource {
    val docs = mutableMapOf<String, RemoteRecord>()
    var updateResult: DataResult = DataResult.Success
    var setResult: DataResult = DataResult.Success

    override fun observeCollection(collectionPath: String): Flow<List<RemoteRecord>> = emptyFlow()
    override suspend fun getCollection(collectionPath: String): List<RemoteRecord> = docs.values.toList()
    override suspend fun getDocument(collectionPath: String, documentId: String): RemoteRecord? =
      docs["$collectionPath/$documentId"]

    override suspend fun setDocument(
      collectionPath: String,
      documentId: String,
      record: RemoteRecord,
    ): DataResult {
      if (setResult is DataResult.Success) {
        docs["$collectionPath/$documentId"] = record
      }
      return setResult
    }

    override suspend fun updateDocument(
      collectionPath: String,
      documentId: String,
      record: RemoteRecord,
    ): DataResult {
      if (updateResult is DataResult.Success) {
        val existing = docs["$collectionPath/$documentId"]?.fields.orEmpty()
        docs["$collectionPath/$documentId"] = MapRemoteRecord(documentId, existing + record.fields)
      }
      return updateResult
    }
  }

  internal class FakeLocalDataSource : LocalJobApplicationDetailsDataSource {
    val apps = mutableMapOf<String, JobApplication>()
    val companies = mutableListOf<Company>()
    val artifacts = mutableMapOf<String, List<TrackerArtifact>>()

    override suspend fun getJobApplication(id: String): JobApplication? = apps[id]
    override suspend fun saveJobApplication(application: JobApplication) {
      apps[application.id] = application
    }

    override suspend fun getCompanies(): List<Company> = companies.toList()
    override suspend fun saveCompanies(companies: List<Company>) {
      this.companies.clear()
      this.companies.addAll(companies)
    }

    override suspend fun getArtifacts(applicationId: String): List<TrackerArtifact>? = artifacts[applicationId]
    override suspend fun saveArtifacts(applicationId: String, artifacts: List<TrackerArtifact>) {
      this.artifacts[applicationId] = artifacts
    }
  }

  private val fakeNetwork = NetworkJobApplicationDetailsDataSource { "https://signed.example/$it" }

  @Test
  fun updateStatus_returnsExplicitFailureWithoutCorruptingCacheOnPermissionDenied() = runTest {
    val remote = FakeRemoteDataSource().apply {
      updateResult = DataResult.Failure(IllegalStateException("PERMISSION_DENIED"))
    }
    val local = FakeLocalDataSource().apply {
      apps["app-1"] = Factory.createJobApplication(id = "app-1", company = "Acme", status = TrackerStatus.DRAFTED)
    }
    val freshness = CacheFreshnessTracker(InMemorySettingsStorage(), MutableClock()).apply {
      markFresh(CacheFreshnessTracker.KEY_APPLICATIONS_LIST)
    }
    val repo = JobApplicationDetailsRepositoryImpl(
      remoteDataSource = RemoteJobApplicationDetailsDataSourceImpl(remote),
      networkDataSource = fakeNetwork,
      localDataSource = local,
      cacheFreshness = freshness,
    )

    val result = repo.updateStatus(
      id = "app-1",
      status = TrackerStatus.SUBMITTED,
      date = "2026-12-08",
      note = "Submitted via portal",
    )

    assertIs<OperationResult.Failure>(result)
    assertEquals("PERMISSION_DENIED", result.message)
    assertEquals(TrackerStatus.DRAFTED, local.apps["app-1"]?.status)
    assertTrue(
      freshness.isFresh(CacheFreshnessTracker.KEY_APPLICATIONS_LIST, CacheFreshnessTracker.DEFAULT_APPLICATIONS_TTL),
    )
  }

  @Test
  fun updateStatus_successUpdatesLocalCacheInvalidatesListAndFormatsLocationMap() = runTest {
    val clock = MutableClock()
    val remote = FakeRemoteDataSource().apply {
      docs["applications/app-1"] = MapRemoteRecord(
        id = "app-1",
        fields = mapOf(
          "company" to "Bank of America",
          "role" to "Feature Lead Android Engineer",
          "status" to "DRAFTED",
          "location" to mapOf(
            "city" to "Charlotte",
            "region" to "NC",
            "country" to "US",
            "roleLocation" to "ONSITE",
          ),
        ),
      )
    }
    val local = FakeLocalDataSource()
    val freshness = CacheFreshnessTracker(InMemorySettingsStorage(), clock).apply {
      markFresh(CacheFreshnessTracker.KEY_APPLICATIONS_LIST)
    }
    val repo = JobApplicationDetailsRepositoryImpl(
      remoteDataSource = RemoteJobApplicationDetailsDataSourceImpl(remote),
      networkDataSource = fakeNetwork,
      localDataSource = local,
      cacheFreshness = freshness,
    )

    val result = repo.updateStatus(
      id = "app-1",
      status = TrackerStatus.SUBMITTED,
      date = "2026-12-08",
      note = "Applied directly",
    )

    assertIs<OperationResult.Success<JobApplication>>(result)
    assertEquals(TrackerStatus.SUBMITTED, result.value.status)
    assertEquals("Charlotte, NC, US (Onsite)", result.value.location)
    assertEquals(TrackerStatus.SUBMITTED, local.apps["app-1"]?.status)
    assertFalse(
      freshness.isFresh(CacheFreshnessTracker.KEY_APPLICATIONS_LIST, CacheFreshnessTracker.DEFAULT_APPLICATIONS_TTL),
    )
    assertTrue(
      freshness.isFresh(
        CacheFreshnessTracker.applicationDetailKey("app-1"),
        CacheFreshnessTracker.DEFAULT_APPLICATIONS_TTL,
      ),
    )

    // After TTL expiration, getJobApplication refreshes from remote instead of returning stale local row
    clock.current += 10.minutes
    remote.docs["applications/app-1"] = MapRemoteRecord(
      id = "app-1",
      fields = mapOf(
        "company" to "Bank of America",
        "status" to "INTERVIEWING",
      ),
    )
    val reloaded = repo.getJobApplication("app-1")
    assertEquals(TrackerStatus.INTERVIEW, reloaded?.status)
  }
}
