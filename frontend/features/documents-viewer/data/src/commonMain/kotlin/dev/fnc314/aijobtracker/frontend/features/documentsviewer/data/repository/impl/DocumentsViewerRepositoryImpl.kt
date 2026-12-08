package dev.fnc314.aijobtracker.frontend.features.documentsviewer.data.repository.impl

import dev.fnc314.aijobtracker.frontend.core.data.source.NetworkDataSource
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.core.network.RemoteNetworkConfig
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.repository.DocumentsViewerRepository
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException

internal class DocumentsViewerRepositoryImpl(private val networkDataSource: NetworkDataSource) :
  DocumentsViewerRepository {
  override suspend fun invoke(url: String): String? {
    val target = if (url.startsWith("gs://")) {
      "${RemoteNetworkConfig.baseUrl}/artifacts/content?url=${url.encodeURLParameter()}"
    } else {
      url
    }
    AppLogger.d(TAG) { "Fetching document url=$url target=$target" }
    return try {
      networkDataSource.get(target).also { content ->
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

  private companion object {
    const val TAG = "DocumentsViewerRepo"
  }
}
