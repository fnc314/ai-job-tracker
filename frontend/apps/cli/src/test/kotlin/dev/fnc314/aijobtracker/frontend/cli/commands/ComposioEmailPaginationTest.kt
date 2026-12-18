package dev.fnc314.aijobtracker.frontend.cli.commands

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ComposioEmailPaginationTest {
  @Test
  fun `fetches all pages up to the requested total`() {
    val requests = mutableListOf<JsonObject>()
    val messages =
      ComposioEmailPagination.fetchMessages(
        request = JsonObject(mapOf("query" to JsonPrimitive("label:JOB"))),
        maxResults = 120,
      ) { pageRequest ->
        requests += pageRequest
        when (requests.size) {
          1 -> page(1, 50, "cursor-2")
          2 -> page(51, 50, "cursor-3")
          3 -> page(101, 50, "cursor-4")
          else -> error("Unexpected extra page request")
        }
      }

    assertEquals(120, messages.size)
    assertEquals(listOf(50, 50, 20), requests.map { it.getValue("max_results").jsonPrimitive.int })
    assertFalse(requests.first().containsKey("page_token"))
    assertEquals("cursor-2", requests[1].getValue("page_token").jsonPrimitive.content)
    assertEquals("cursor-3", requests[2].getValue("page_token").jsonPrimitive.content)
  }

  @Test
  fun `stops when response has no next page token`() {
    var requestCount = 0
    val messages =
      ComposioEmailPagination.fetchMessages(
        request = JsonObject(emptyMap()),
        maxResults = 100,
      ) {
        requestCount++
        JsonObject(mapOf("data" to JsonObject(mapOf("messages" to JsonArray(listOf(JsonPrimitive("one")))))))
      }

    assertEquals(1, requestCount)
    assertEquals(1, messages.size)
    assertTrue(messages.single() == JsonPrimitive("one"))
  }

  @Test
  fun `stops when a page token repeats`() {
    var requestCount = 0
    val messages =
      ComposioEmailPagination.fetchMessages(
        request = JsonObject(emptyMap()),
        maxResults = 200,
      ) { pageRequest ->
        requestCount++
        if (requestCount == 1) {
          assertFalse(pageRequest.containsKey("page_token"))
        } else {
          assertEquals("cursor", pageRequest.getValue("page_token").jsonPrimitive.content)
        }
        JsonObject(
          mapOf(
            "data" to
              JsonObject(
                mapOf(
                  "messages" to JsonArray(listOf(JsonPrimitive(requestCount))),
                  "nextPageToken" to JsonPrimitive("cursor"),
                ),
              ),
          ),
        )
      }

    assertEquals(2, requestCount)
    assertEquals(2, messages.size)
  }

  private fun page(
    start: Int,
    count: Int,
    nextPageToken: String,
  ): JsonElement = JsonObject(
    mapOf(
      "messages" to JsonArray((start until start + count).map(::JsonPrimitive)),
      "nextPageToken" to JsonPrimitive(nextPageToken),
    ),
  )
}
