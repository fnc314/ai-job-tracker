package dev.fnc314.aijobtracker.backend.skills.runtime

import dev.fnc314.aijobtracker.records.parser.SkillId
import dev.fnc314.aijobtracker.records.parser.SkillToolErrorRecord
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SkillRuntimeTest {
  @Test
  fun `SkillExecutionMode defaults to AUTO and rejects invalid input`() {
    assertEquals(SkillExecutionMode.AUTO, SkillExecutionMode.fromArg(null))
    assertEquals(SkillExecutionMode.AUTO, SkillExecutionMode.fromArg("  "))
    assertEquals(SkillExecutionMode.LOCAL, SkillExecutionMode.fromArg("local"))
    assertEquals(SkillExecutionMode.REMOTE, SkillExecutionMode.fromArg("REMOTE"))
    assertFailsWith<IllegalArgumentException> {
      SkillExecutionMode.fromArg("cloud-only")
    }
  }

  @Test
  fun `SkillHttpClientFactory retries 429 and sends browser User-Agent`() = runTest {
    var attempts = 0
    val mockEngine = MockEngine { request ->
      attempts++
      assertTrue(request.headers[HttpHeaders.UserAgent]?.contains("Chrome") == true)
      if (attempts < 2) {
        respond(
          content = """{"error":"rate limited"}""",
          status = HttpStatusCode.TooManyRequests,
          headers = headersOf(HttpHeaders.ContentType, "application/json"),
        )
      } else {
        respond(
          content = """{"ok":true}""",
          status = HttpStatusCode.OK,
          headers = headersOf(HttpHeaders.ContentType, "application/json"),
        )
      }
    }

    val client = SkillHttpClientFactory.create(engine = mockEngine, maxRetries = 2)
    val response = client.get("https://example.test/jobs")
    assertEquals(HttpStatusCode.OK, response.status)
    assertEquals("""{"ok":true}""", response.bodyAsText())
    assertEquals(2, attempts)
    client.close()
  }

  @Test
  fun `SkillModeRouter enforces LOCAL, AUTO fallback, AUTO 4xx rethrow, and REMOTE fail-fast`() = runTest {
    val localResult = SkillModeRouter.dispatch(
      mode = SkillExecutionMode.LOCAL,
      remoteUrl = "https://backend.example.com",
      apiKey = "secret",
      remoteCall = { _, _ -> "remote" },
      localCall = { "local" },
    )
    assertEquals("local", localResult)

    val autoUnconfigured = SkillModeRouter.dispatch(
      mode = SkillExecutionMode.AUTO,
      remoteUrl = null,
      apiKey = null,
      remoteCall = { _, _ -> "remote" },
      localCall = { "local" },
    )
    assertEquals("local", autoUnconfigured)

    val autoFallbackOnIo = SkillModeRouter.dispatch(
      mode = SkillExecutionMode.AUTO,
      remoteUrl = "https://backend.example.com/",
      apiKey = "k",
      remoteCall = { baseUrl, key ->
        assertEquals("https://backend.example.com", baseUrl)
        assertEquals("k", key)
        throw IOException("connection refused")
      },
      localCall = { "local-fallback" },
    )
    assertEquals("local-fallback", autoFallbackOnIo)

    assertFailsWith<SkillRemoteClientException> {
      SkillModeRouter.dispatch(
        mode = SkillExecutionMode.AUTO,
        remoteUrl = "https://backend.example.com",
        apiKey = null,
        remoteCall = { _, _ -> throw SkillRemoteClientException(400, "bad query") },
        localCall = { "should-not-fallback" },
      )
    }

    assertFailsWith<SkillRemoteTransportException> {
      SkillModeRouter.dispatch(
        mode = SkillExecutionMode.REMOTE,
        remoteUrl = "",
        apiKey = null,
        remoteCall = { _, _ -> "remote" },
        localCall = { "local" },
      )
    }
  }

  @Test
  fun `SkillOutputRenderer formats tables, plain blocks, and error JSON`() {
    val table = SkillOutputRenderer.renderTable(
      headers = listOf("Portal", "Title"),
      rows = listOf(listOf("ashby-search", "Principal Android")),
    )
    assertTrue(table.contains("Portal"))
    assertTrue(table.contains("ashby-search"))

    val errJson = SkillOutputRenderer.renderError(
      SkillToolErrorRecord(
        error = "timeout",
        code = "TIMEOUT",
        skillId = SkillId.Search.TALEO,
        retryable = true,
      ),
    )
    assertTrue(errJson.contains("taleo-search"))
    assertTrue(errJson.contains("TIMEOUT"))
  }
}
