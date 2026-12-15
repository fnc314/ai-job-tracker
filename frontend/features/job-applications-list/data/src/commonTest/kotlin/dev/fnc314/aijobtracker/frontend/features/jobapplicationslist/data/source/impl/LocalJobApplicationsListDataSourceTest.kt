package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.data.database.AppDatabase
import dev.fnc314.aijobtracker.frontend.core.data.database.DatabaseHolder
import dev.fnc314.aijobtracker.frontend.core.data.database.dao.ApplyAssistantDao
import dev.fnc314.aijobtracker.frontend.core.data.database.dao.JobApplicationDao
import dev.fnc314.aijobtracker.frontend.core.data.database.entity.JobApplicationEntity
import dev.fnc314.aijobtracker.frontend.core.data.factory.Factory
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.Uuid7
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class)
internal class LocalJobApplicationsListDataSourceTest {

  @Test
  fun `given memory cache when applications are saved and replaced then observer emits every snapshot`() = runTest {
    val dataSource = LocalJobApplicationsListDataSourceImpl(DatabaseHolder(database = null))
    val emissions = mutableListOf<List<JobApplication>>()
    val collection = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler), CoroutineStart.UNDISPATCHED) {
      dataSource.observeJobApplications().take(3).toList(emissions)
    }
    val first = listOf(Factory.createJobApplication(id = "first", company = "First Co"))
    val replacement = listOf(Factory.createJobApplication(id = "second", company = "Second Co"))

    dataSource.saveJobApplications(first)
    dataSource.clearAndSaveJobApplications(replacement)
    collection.join()

    assertEquals(listOf(emptyList(), first, replacement), emissions)
  }

  @Test
  fun `given dao cancellation when loading applications then rethrow cancellation`() = runTest {
    val cancellation = CancellationException("DAO operation cancelled")
    val dataSource = LocalJobApplicationsListDataSourceImpl(
      DatabaseHolder(FakeAppDatabase(CancellationJobApplicationDao(cancellation))),
    )

    val thrown = try {
      dataSource.getJobApplications()
      null
    } catch (exception: CancellationException) {
      exception
    }

    assertSame(cancellation, thrown)
  }

  private class FakeAppDatabase(private val dao: JobApplicationDao) : AppDatabase() {
    override fun jobApplicationDao(): JobApplicationDao = dao

    override fun applyAssistantDao(): ApplyAssistantDao = error("The test database does not use this DAO")

    override suspend fun clearAllTables() = Unit
  }

  private class CancellationJobApplicationDao(private val cancellation: CancellationException) : JobApplicationDao {
    override fun observeAll(): Flow<List<JobApplicationEntity>> = emptyFlow()

    override suspend fun getAll(): List<JobApplicationEntity> = throw cancellation

    override suspend fun getByUuid(uuid: Uuid7): JobApplicationEntity? = null

    override suspend fun getBySlugId(slugId: String): JobApplicationEntity? = null

    override suspend fun getByIdOrUuid(idOrUuidString: String): JobApplicationEntity? = null

    override suspend fun insertAll(applications: List<JobApplicationEntity>) = Unit

    override suspend fun insert(application: JobApplicationEntity) = Unit

    override suspend fun deleteByUuid(uuid: Uuid7) = Unit

    override suspend fun deleteBySlugId(slugId: String) = Unit

    override suspend fun deleteAll() = Unit
  }
}
