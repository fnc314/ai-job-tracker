package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.data.source.NetworkDataSource
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.core.network.RemoteNetworkConfig
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.NetworkJobApplicationDetailsDataSource
import io.ktor.http.encodeURLParameter

/**
 * Default [NetworkJobApplicationDetailsDataSource] requesting signed artifact URLs from the backend API.
 */
internal class NetworkJobApplicationDetailsDataSourceImpl(
  private val networkDataSource: NetworkDataSource,
  private val baseUrl: String = RemoteNetworkConfig.baseUrl,
) : NetworkJobApplicationDetailsDataSource {
  override suspend fun invoke(path: String): String {
    val normalizedBaseUrl = baseUrl.trimEnd('/')
    val requestUrl = "$normalizedBaseUrl/artifacts/link?url=${path.encodeURLParameter()}"
    AppLogger.d(TAG) { "Requesting signed artifact link path=$path" }
    val signedPath = networkDataSource.get(requestUrl).trim()
    if (!signedPath.startsWith("/artifacts/content?")) {
      AppLogger.e(TAG) { "Invalid artifact link response for path=$path: $signedPath" }
    }
    require(signedPath.startsWith("/artifacts/content?")) {
      "The backend returned an invalid artifact link."
    }
    return "$normalizedBaseUrl$signedPath".also {
      AppLogger.d(TAG) { "Resolved signed artifact link for path=$path" }
    }
  }

  private companion object {
    private const val TAG = "NetJobAppDetailsDS"
  }
}
