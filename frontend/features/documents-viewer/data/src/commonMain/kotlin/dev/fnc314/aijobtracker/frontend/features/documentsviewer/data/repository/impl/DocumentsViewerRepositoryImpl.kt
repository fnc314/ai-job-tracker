package dev.fnc314.aijobtracker.frontend.features.documentsviewer.data.repository.impl

import dev.fnc314.aijobtracker.frontend.core.data.source.NetworkDataSource
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.core.network.RemoteNetworkConfig
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.repository.DocumentsViewerRepository
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException

/** Default [DocumentsViewerRepository] implementation fetching text and binary documents over HTTP. */
internal class DocumentsViewerRepositoryImpl(private val networkDataSource: NetworkDataSource) :
  DocumentsViewerRepository {
  override suspend fun fetchText(url: String): String? {
    val target = resolveTarget(url)
    val headers = authenticationHeaders(target)
    AppLogger.d(TAG) { "Fetching document url=$url target=$target hasApiKey=${headers.isNotEmpty()}" }
    return try {
      networkDataSource.get(target, headers).also { content ->
        AppLogger.d(TAG) { "Loaded document target=$target chars=${content.length}" }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: IOException) {
      AppLogger.e(TAG, e) { "Failed to load document url=$url target=$target" }
      null
    } catch (e: IllegalStateException) {
      AppLogger.e(TAG, e) { "Failed to load document url=$url target=$target" }
      null
    }
  }

  override suspend fun fetchBytes(url: String): ByteArray? {
    val target = resolveTarget(url)
    val headers = authenticationHeaders(target)
    AppLogger.d(TAG) { "Fetching binary document url=$url target=$target hasApiKey=${headers.isNotEmpty()}" }
    return try {
      networkDataSource.getBytes(target, headers).also { bytes ->
        AppLogger.d(TAG) { "Loaded binary document target=$target bytes=${bytes.size}" }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: IOException) {
      AppLogger.e(TAG, e) { "Failed to load binary document url=$url target=$target" }
      null
    } catch (e: IllegalStateException) {
      AppLogger.e(TAG, e) { "Failed to load binary document url=$url target=$target" }
      null
    }
  }

  private fun resolveTarget(url: String): String = if (url.startsWith("gs://")) {
    "${RemoteNetworkConfig.baseUrl}/artifacts/content?url=${url.encodeURLParameter()}"
  } else {
    url
  }

  private fun authenticationHeaders(target: String): Map<String, String> {
    val baseUrl = RemoteNetworkConfig.baseUrl
    val targetsBackend = target == baseUrl || target.startsWith("$baseUrl/")
    val apiKey = RemoteNetworkConfig.apiKey?.takeIf(String::isNotBlank)
    return if (targetsBackend && apiKey != null) {
      mapOf(RemoteNetworkConfig.API_KEY_HEADER to apiKey)
    } else {
      emptyMap()
    }
  }

  private companion object {
    private const val TAG = "AIJT:DocumentsRepo"
  }
}
