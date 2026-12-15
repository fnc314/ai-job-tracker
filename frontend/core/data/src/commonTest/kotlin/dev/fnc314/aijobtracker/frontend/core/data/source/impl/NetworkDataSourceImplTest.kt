package dev.fnc314.aijobtracker.frontend.core.data.source.impl

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertFailsWith

internal class NetworkDataSourceImplTest {
  @Test
  fun `given a not found response when fetching text then reject the response body`() = runTest {
    val client = notFoundClient()
    try {
      assertFailsWith<IOException> {
        NetworkDataSourceImpl(client).get("https://backend.example.test/artifacts/content")
      }
    } finally {
      client.close()
    }
  }

  @Test
  fun `given a not found response when fetching bytes then reject the response body`() = runTest {
    val client = notFoundClient()
    try {
      assertFailsWith<IOException> {
        NetworkDataSourceImpl(client).getBytes("https://backend.example.test/artifacts/content")
      }
    } finally {
      client.close()
    }
  }

  private fun notFoundClient(): HttpClient = HttpClient(
    MockEngine {
      respond("Artifact not found", status = HttpStatusCode.NotFound)
    },
  )
}
