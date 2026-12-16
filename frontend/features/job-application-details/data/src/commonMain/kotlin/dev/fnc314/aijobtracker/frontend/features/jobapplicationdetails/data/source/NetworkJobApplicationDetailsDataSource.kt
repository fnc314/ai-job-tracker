package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source

import dev.fnc314.aijobtracker.frontend.core.data.source.NetworkDataSource

/** Network data source for resolving signed download URLs for application artifacts. */
internal fun interface NetworkJobApplicationDetailsDataSource {
  /** Resolves a signed download URL for the artifact at [path]. */
  suspend operator fun invoke(path: String): String
}
