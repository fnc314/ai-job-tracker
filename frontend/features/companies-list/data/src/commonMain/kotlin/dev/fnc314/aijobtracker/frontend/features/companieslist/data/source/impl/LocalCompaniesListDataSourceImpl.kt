package dev.fnc314.aijobtracker.frontend.features.companieslist.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.source.LocalCompaniesListDataSource

/** In-memory local implementation of [LocalCompaniesListDataSource]. */
internal class LocalCompaniesListDataSourceImpl : LocalCompaniesListDataSource {
  private val memoryCache = mutableListOf<Company>()

  override suspend fun getCompanies(): List<Company> = memoryCache.toList().also {
    AppLogger.d(TAG) { "getCompanies count=${it.size}" }
  }

  override suspend fun saveCompanies(companies: List<Company>) {
    memoryCache.clear()
    memoryCache.addAll(companies)
    AppLogger.d(TAG) { "saveCompanies count=${companies.size}" }
  }

  override suspend fun clearAndSaveCompanies(companies: List<Company>) {
    memoryCache.clear()
    memoryCache.addAll(companies)
    AppLogger.d(TAG) { "clearAndSaveCompanies count=${companies.size}" }
  }

  private companion object {
    private const val TAG = "LocalCompaniesListDS"
  }
}
