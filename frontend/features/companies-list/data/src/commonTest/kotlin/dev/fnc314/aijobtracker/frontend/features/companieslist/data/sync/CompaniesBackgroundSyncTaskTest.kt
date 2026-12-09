package dev.fnc314.aijobtracker.frontend.features.companieslist.data.sync

import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.sync.SyncTaskResult
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.repository.CompaniesListRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class CompaniesBackgroundSyncTaskTest {

  private class FakeRepository(var companies: List<Company>) : CompaniesListRepository {
    var failure: Exception? = null
    var forceRefreshValues = emptyList<Boolean>()

    override suspend fun invoke(forceRefresh: Boolean): List<Company> {
      forceRefreshValues = forceRefreshValues + forceRefresh
      failure?.let { throw it }
      return companies
    }
  }

  private fun company(id: String): Company = Company(
    id = id,
    name = id,
    aliases = emptyList(),
    website = null,
    industry = null,
    createdAt = null,
    updatedAt = null,
  )

  @Test
  fun `given a successful company refresh when sync runs then it returns item count and delta`() = runTest {
    val companies = listOf(company("one"), company("two"))
    val repository = FakeRepository(companies)
    val task = CompaniesBackgroundSyncTask(repository)

    val result = task.sync(forceRefresh = false)

    assertIs<OperationResult.Success<SyncTaskResult>>(result)
    assertEquals(SyncTaskResult(itemCount = 2, hasDelta = true), result.value)
    assertEquals(listOf(true), repository.forceRefreshValues)
  }

  @Test
  fun `given a repository exception when sync runs then it returns an explicit failure`() = runTest {
    val repository = FakeRepository(emptyList()).apply {
      failure = IllegalStateException("Companies unavailable")
    }
    val task = CompaniesBackgroundSyncTask(repository)

    val result = task.sync(forceRefresh = true)

    assertIs<OperationResult.Failure>(result)
    assertEquals("Companies unavailable", result.message)
    assertEquals("Companies unavailable", result.cause?.message)
  }

  @Test
  fun `given repository cancellation when sync runs then cancellation is rethrown`() = runTest {
    val repository = FakeRepository(emptyList()).apply {
      failure = CancellationException("cancelled")
    }
    val task = CompaniesBackgroundSyncTask(repository)

    assertFailsWith<CancellationException> { task.sync(forceRefresh = true) }
  }
}
