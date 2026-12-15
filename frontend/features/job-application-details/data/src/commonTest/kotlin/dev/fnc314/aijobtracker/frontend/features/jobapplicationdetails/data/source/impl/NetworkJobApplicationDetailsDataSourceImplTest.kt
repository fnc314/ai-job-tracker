package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.artifacts.factory.ArtifactFactory
import dev.fnc314.aijobtracker.frontend.core.data.source.NetworkDataSource
import io.ktor.client.HttpClient
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class NetworkJobApplicationDetailsDataSourceImplTest {

  @Test
  fun `given a gs uri when resolving artifact url then request a short lived content link`() = runTest {
    val signedPath =
      "/artifacts/content?url=gs%3A%2F%2Fassets-bucket%2Fartifacts%2Fapp%2Fcv.pdf" +
        "&expires=123&signature=signature"
    val networkDataSource = FakeNetworkDataSource(signedPath)
    val dataSource = NetworkJobApplicationDetailsDataSourceImpl(
      networkDataSource = networkDataSource,
      baseUrl = "https://backend.example.test/",
    )

    val url = dataSource("gs://assets-bucket/artifacts/app/cv.pdf")

    assertEquals(
      "https://backend.example.test/artifacts/link?url=gs%3A%2F%2Fassets-bucket%2Fartifacts%2Fapp%2Fcv.pdf",
      networkDataSource.requestedUrl,
    )
    assertEquals("https://backend.example.test$signedPath", url)
    assertFalse(url.contains("jobsearch-artifacts"))
  }

  @Test
  fun `given a gs uri when parsing storage then extract bucket and object path`() {
    val storage = ArtifactFactory.parseStorageUrl("gs://assets-bucket/artifacts/app/cv.pdf")

    assertEquals("assets-bucket", storage?.bucket)
    assertEquals("artifacts/app/cv.pdf", storage?.path)
    assertNull(ArtifactFactory.parseStorageUrl("https://storage.googleapis.com/assets-bucket/cv.pdf"))
  }

  internal class FakeNetworkDataSource(private val response: String) : NetworkDataSource {
    var requestedUrl: String? = null
      private set

    override val client: HttpClient
      get() = error("The test data source does not use a client")

    override suspend fun get(url: String, headers: Map<String, String>): String {
      requestedUrl = url
      return response
    }

    override suspend fun getBytes(url: String, headers: Map<String, String>): ByteArray =
      error("The test data source does not fetch binary content")

    override suspend fun postJson(
      url: String,
      jsonBody: String,
      headers: Map<String, String>,
    ): String = error("The test data source does not make POST requests")
  }
}
