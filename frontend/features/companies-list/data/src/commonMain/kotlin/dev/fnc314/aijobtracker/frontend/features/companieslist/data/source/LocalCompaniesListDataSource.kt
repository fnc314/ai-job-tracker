package dev.fnc314.aijobtracker.frontend.features.companieslist.data.source

import dev.fnc314.aijobtracker.frontend.core.data.model.Company

/**
 * Local cache contract for companies list.
 */
internal interface LocalCompaniesListDataSource {
  /** Returns all cached companies. */
  suspend fun getCompanies(): List<Company>

  /** Saves [companies] into the local cache. */
  suspend fun saveCompanies(companies: List<Company>)

  /** Replaces all cached companies with [companies]. */
  suspend fun clearAndSaveCompanies(companies: List<Company>)
}
