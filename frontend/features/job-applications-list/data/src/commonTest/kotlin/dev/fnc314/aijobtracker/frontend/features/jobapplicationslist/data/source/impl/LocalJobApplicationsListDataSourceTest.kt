package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.data.database.DatabaseHolder
import dev.fnc314.aijobtracker.frontend.core.data.factory.Factory
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class LocalJobApplicationsListDataSourceTest {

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
}
