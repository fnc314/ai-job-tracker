package dev.fnc314.aijobtracker.frontend.features.companieslist.data.repository.impl

import dev.fnc314.aijobtracker.frontend.core.data.cache.CacheFreshnessTracker
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.source.LocalCompaniesListDataSource
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.source.RemoteCompaniesListDataSource
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.source.impl.LocalCompaniesListDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.source.impl.RemoteCompaniesListDataSourceImpl
import dev.fnc314.aijobtracker.frontend.features.companieslist.domain.repository.CompaniesListRepository

/** Creates a [CompaniesListRepository] from [remoteDataSource] and [cacheFreshness]. */
public fun createCompaniesListRepository(
  remoteDataSource: RemoteDataSource,
  cacheFreshness: CacheFreshnessTracker,
): CompaniesListRepository = CompaniesListRepositoryImpl(
  LocalCompaniesListDataSourceImpl(),
  RemoteCompaniesListDataSourceImpl(remoteDataSource),
  cacheFreshness,
)

/** Default [CompaniesListRepository] implementation with TTL-based local cache freshness. */
internal class CompaniesListRepositoryImpl(
  private val localDataSource: LocalCompaniesListDataSource,
  private val remoteDataSource: RemoteCompaniesListDataSource,
  private val cacheFreshness: CacheFreshnessTracker,
) : CompaniesListRepository {

  override suspend operator fun invoke(forceRefresh: Boolean): List<Company> {
    if (forceRefresh) {
      cacheFreshness.invalidate(CacheFreshnessTracker.KEY_COMPANIES_LIST)
    } else if (
      cacheFreshness.isFresh(
        CacheFreshnessTracker.KEY_COMPANIES_LIST,
        CacheFreshnessTracker.DEFAULT_COMPANIES_TTL,
      )
    ) {
      return localDataSource.getCompanies()
    }

    val remoteCompanies = remoteDataSource()
    localDataSource.clearAndSaveCompanies(remoteCompanies)
    cacheFreshness.markFresh(CacheFreshnessTracker.KEY_COMPANIES_LIST)
    return remoteCompanies
  }
}
