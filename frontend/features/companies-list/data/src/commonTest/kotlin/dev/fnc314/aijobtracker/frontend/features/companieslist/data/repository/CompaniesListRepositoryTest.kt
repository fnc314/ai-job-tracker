package dev.fnc314.aijobtracker.frontend.features.companieslist.data.repository

import dev.fnc314.aijobtracker.frontend.core.data.cache.CacheFreshnessTracker
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.data.settings.SettingsStorage
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.repository.impl.CompaniesListRepositoryImpl
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.source.LocalCompaniesListDataSource
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.source.RemoteCompaniesListDataSource
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class CompaniesListRepositoryTest {

  private class InMemorySettingsStorage : SettingsStorage {
    private val values = mutableMapOf<String, String>()

    override fun getString(key: String): String? = values[key]

    override fun putString(key: String, value: String) {
      values[key] = value
    }
  }

  private class MutableClock(var current: Instant = Instant.parse("2026-12-08T12:00:00Z")) : Clock {
    override fun now(): Instant = current

    fun advanceBy(duration: Duration) {
      current += duration
    }
  }

  internal class FakeLocalDataSource(initial: List<Company>) : LocalCompaniesListDataSource {
    var companies = initial

    override suspend fun getCompanies(): List<Company> = companies

    override suspend fun saveCompanies(companies: List<Company>) {
      this.companies = companies
    }

    override suspend fun clearAndSaveCompanies(companies: List<Company>) {
      this.companies = companies
    }
  }

  internal class FakeRemoteDataSource(var companies: List<Company>) : RemoteCompaniesListDataSource {
    var callCount = 0
    var failure: Exception? = null

    override suspend fun invoke(): List<Company> {
      callCount++
      failure?.let { throw it }
      return companies
    }
  }

  private fun createFreshness(clock: MutableClock): CacheFreshnessTracker =
    CacheFreshnessTracker(InMemorySettingsStorage(), clock)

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
  fun `given a fresh company cache when repository is called normally then it returns cache`() = runTest {
    val clock = MutableClock()
    val freshness = createFreshness(clock).apply {
      markFresh(CacheFreshnessTracker.KEY_COMPANIES_LIST)
    }
    val cached = listOf(company("cached"))
    val local = FakeLocalDataSource(cached)
    val remote = FakeRemoteDataSource(listOf(company("remote")))
    val repository = CompaniesListRepositoryImpl(local, remote, freshness)

    val result = repository(forceRefresh = false)

    assertEquals(cached, result)
    assertEquals(0, remote.callCount)
  }

  @Test
  fun `given an expired company cache when repository is called normally then it refreshes and marks cache fresh`() =
    runTest {
      val clock = MutableClock()
      val freshness = createFreshness(clock).apply {
        markFresh(CacheFreshnessTracker.KEY_COMPANIES_LIST)
      }
      clock.advanceBy(CacheFreshnessTracker.DEFAULT_COMPANIES_TTL + 1.seconds)
      val local = FakeLocalDataSource(listOf(company("stale")))
      val remoteCompanies = listOf(company("fresh"))
      val remote = FakeRemoteDataSource(remoteCompanies)
      val repository = CompaniesListRepositoryImpl(local, remote, freshness)

      val result = repository(forceRefresh = false)

      assertEquals(remoteCompanies, result)
      assertEquals(remoteCompanies, local.companies)
      assertEquals(1, remote.callCount)
      assertTrue(
        freshness.isFresh(
          CacheFreshnessTracker.KEY_COMPANIES_LIST,
          CacheFreshnessTracker.DEFAULT_COMPANIES_TTL,
        ),
      )
    }

  @Test
  fun `given a forced refresh that fails when repository is called then freshness is invalidated`() = runTest {
    val clock = MutableClock()
    val freshness = createFreshness(clock).apply {
      markFresh(CacheFreshnessTracker.KEY_COMPANIES_LIST)
    }
    val remote = FakeRemoteDataSource(emptyList()).apply {
      failure = IllegalStateException("Remote unavailable")
    }
    val repository = CompaniesListRepositoryImpl(FakeLocalDataSource(emptyList()), remote, freshness)

    val failure = assertFailsWith<IllegalStateException> {
      repository(forceRefresh = true)
    }

    assertEquals("Remote unavailable", failure.message)
    assertFalse(
      freshness.isFresh(
        CacheFreshnessTracker.KEY_COMPANIES_LIST,
        CacheFreshnessTracker.DEFAULT_COMPANIES_TTL,
      ),
    )
  }
}
