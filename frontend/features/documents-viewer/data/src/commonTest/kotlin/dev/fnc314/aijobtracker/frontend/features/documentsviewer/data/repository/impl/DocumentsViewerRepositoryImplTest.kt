package dev.fnc314.aijobtracker.frontend.features.documentsviewer.data.repository.impl

import dev.fnc314.aijobtracker.frontend.core.data.source.NetworkDataSource
import dev.fnc314.aijobtracker.frontend.core.network.RemoteNetworkConfig
import io.ktor.client.HttpClient
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DocumentsViewerRepositoryImplTest {
  @Test
  fun `given a cloud text artifact when fetching then use authenticated backend endpoint`() = runTest {
    val originalBaseUrl = RemoteNetworkConfig.baseUrl
    val originalApiKey = RemoteNetworkConfig.apiKey
    try {
      RemoteNetworkConfig.baseUrl = "https://backend.example.test"
      RemoteNetworkConfig.apiKey = "test-api-key"
      val networkDataSource = FakeNetworkDataSource(textResponse = "# CV")
      val repository = DocumentsViewerRepositoryImpl(networkDataSource)

      val content = repository.fetchText("gs://assets-bucket/artifacts/cv.md")

      assertEquals("# CV", content)
      assertEquals(
        "https://backend.example.test/artifacts/content?url=gs%3A%2F%2Fassets-bucket%2Fartifacts%2Fcv.md",
        networkDataSource.requestedTextUrl,
      )
      assertEquals(
        mapOf(RemoteNetworkConfig.API_KEY_HEADER to "test-api-key"),
        networkDataSource.requestedTextHeaders,
      )
    } finally {
      RemoteNetworkConfig.baseUrl = originalBaseUrl
      RemoteNetworkConfig.apiKey = originalApiKey
    }
  }

  @Test
  fun `given a cloud binary artifact when fetching then preserve bytes and authenticate backend request`() = runTest {
    val originalBaseUrl = RemoteNetworkConfig.baseUrl
    val originalApiKey = RemoteNetworkConfig.apiKey
    val expectedBytes = byteArrayOf(0, -1, 0x7f, -128)
    try {
      RemoteNetworkConfig.baseUrl = "https://backend.example.test"
      RemoteNetworkConfig.apiKey = "test-api-key"
      val networkDataSource = FakeNetworkDataSource(binaryResponse = expectedBytes)
      val repository = DocumentsViewerRepositoryImpl(networkDataSource)

      val bytes = repository.fetchBytes("gs://assets-bucket/artifacts/cv.pdf")

      assertContentEquals(expectedBytes, bytes)
      assertTrue(networkDataSource.requestedBytesUrl?.startsWith("https://backend.example.test/") == true)
      assertEquals(
        mapOf(RemoteNetworkConfig.API_KEY_HEADER to "test-api-key"),
        networkDataSource.requestedBytesHeaders,
      )
    } finally {
      RemoteNetworkConfig.baseUrl = originalBaseUrl
      RemoteNetworkConfig.apiKey = originalApiKey
    }
  }

  @Test
  fun `given a third-party url when fetching text then do not send backend api key`() = runTest {
    val originalBaseUrl = RemoteNetworkConfig.baseUrl
    val originalApiKey = RemoteNetworkConfig.apiKey
    try {
      RemoteNetworkConfig.baseUrl = "https://backend.example.test"
      RemoteNetworkConfig.apiKey = "test-api-key"
      val networkDataSource = FakeNetworkDataSource(textResponse = "Public text")
      val repository = DocumentsViewerRepositoryImpl(networkDataSource)

      repository.fetchText("https://files.example.test/document.md")

      assertEquals(emptyMap(), networkDataSource.requestedTextHeaders)
    } finally {
      RemoteNetworkConfig.baseUrl = originalBaseUrl
      RemoteNetworkConfig.apiKey = originalApiKey
    }
  }

  internal class FakeNetworkDataSource(
    private val textResponse: String = "",
    private val binaryResponse: ByteArray = byteArrayOf(),
  ) : NetworkDataSource {
    var requestedTextUrl: String? = null
      private set
    var requestedTextHeaders: Map<String, String>? = null
      private set
    var requestedBytesUrl: String? = null
      private set
    var requestedBytesHeaders: Map<String, String>? = null
      private set

    override val client: HttpClient
      get() = error("The test data source does not use a client")

    override suspend fun get(url: String, headers: Map<String, String>): String {
      requestedTextUrl = url
      requestedTextHeaders = headers
      return textResponse
    }

    override suspend fun getBytes(url: String, headers: Map<String, String>): ByteArray {
      requestedBytesUrl = url
      requestedBytesHeaders = headers
      return binaryResponse
    }

    override suspend fun postJson(
      url: String,
      jsonBody: String,
      headers: Map<String, String>,
    ): String {
      error("The test data source does not make POST requests")
    }
  }
}
