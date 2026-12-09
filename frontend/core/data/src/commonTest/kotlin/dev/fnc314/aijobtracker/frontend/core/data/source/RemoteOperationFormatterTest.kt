package dev.fnc314.aijobtracker.frontend.core.data.source

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class RemoteOperationFormatterTest {

  /** Verifies default and explicit project URL formatting and leading-slash cleanup. */
  @Test
  fun buildUrlUsesDefaultAndCustomProjectIdsAndStripsLeadingSlashes() {
    assertEquals(
      "firestore://${RemoteOperationFormatter.DEFAULT_PROJECT_ID}/applications",
      RemoteOperationFormatter.buildUrl("", "/applications"),
    )
    assertEquals(
      "firestore://custom-project/applications/one",
      RemoteOperationFormatter.buildUrl("custom-project", "///applications/one"),
    )
  }

  /** Verifies known Firestore authorization, lookup, and connectivity status mappings. */
  @Test
  fun mapErrorStatusMapsFirestoreAndTransportTokens() {
    assertEquals(403 to "Permission Denied", RemoteOperationFormatter.mapErrorStatus(Exception("PERMISSION_DENIED")))
    assertEquals(401 to "Unauthenticated", RemoteOperationFormatter.mapErrorStatus(Exception("UNAUTHENTICATED")))
    assertEquals(404 to "Not Found", RemoteOperationFormatter.mapErrorStatus(Exception("NOT_FOUND")))
    assertEquals(null to "Unavailable", RemoteOperationFormatter.mapErrorStatus(Exception("UNAVAILABLE")))
    assertEquals(500 to "Firestore Error", RemoteOperationFormatter.mapErrorStatus(Exception("unexpected")))
  }

  /** Verifies a collection summary has the expected compact JSON content. */
  @Test
  fun formatCollectionSummaryIncludesCollectionCountAndSource() {
    assertEquals(
      """{"collection":"applications","count":175,"source":"SERVER"}""",
      RemoteOperationFormatter.formatCollectionSummary("applications", 175, "SERVER"),
    )
  }

  /** Verifies document summaries encode existence and fields as JSON. */
  @Test
  fun formatDocumentSummaryIncludesPathExistenceFieldsAndSource() {
    val summary = RemoteOperationFormatter.formatDocumentSummary(
      path = "applications/app-1",
      exists = true,
      fields = mapOf("name" to "Engineer"),
      source = "SERVER",
    )

    assertEquals(
      """{"path":"applications/app-1","exists":true,"fields":{"name":"Engineer"},"source":"SERVER"}""",
      summary,
    )
  }

  /** Verifies nested maps, lists, primitive values, and nulls are recursively serialized. */
  @Test
  fun formatFieldsPayloadSerializesNestedValues() {
    val payload = RemoteOperationFormatter.formatFieldsPayload(
      mapOf(
        "text" to "hello",
        "count" to 3,
        "enabled" to true,
        "nested" to mapOf("items" to listOf("value", null, 2)),
        "nothing" to null,
      ),
    )

    val json = Json.parseToJsonElement(payload).jsonObject
    assertEquals("hello", json.getValue("text").jsonPrimitive.content)
    assertEquals("3", json.getValue("count").jsonPrimitive.content)
    assertEquals("true", json.getValue("enabled").jsonPrimitive.content)
    assertEquals("[\"value\",null,2]", json.getValue("nested").jsonObject.getValue("items").toString())
    assertEquals("null", json.getValue("nothing").toString())
  }

  /** Verifies document and payload bodies stay within the configured maximum and end in an ellipsis. */
  @Test
  fun formattersTruncateLargeBodiesToMaximumLength() {
    val largeValue = "x".repeat(RemoteOperationFormatter.MAX_BODY_CHARS)
    val payload = RemoteOperationFormatter.formatFieldsPayload(mapOf("value" to largeValue))
    val summary = RemoteOperationFormatter.formatDocumentSummary(
      path = "applications/app-1",
      exists = true,
      fields = mapOf("value" to largeValue),
      source = "SERVER",
    )

    listOf(payload, summary).forEach { body ->
      assertEquals(RemoteOperationFormatter.MAX_BODY_CHARS, body.length)
      assertTrue(body.endsWith("..."))
    }
  }

  /** Verifies truncation does not split a surrogate pair and handles budgets smaller than the suffix. */
  @Test
  fun truncatePreservesUnicodeBoundariesAndSmallLimits() {
    val emoji = "\uD83D\uDE00"
    val truncated = RemoteOperationFormatter.truncate("aaaa" + emoji + "bbbb", 8)

    assertEquals(7, truncated.length)
    assertEquals("aaaa...", truncated)
    assertEquals("a", RemoteOperationFormatter.truncate("abcdef", 1))
    assertEquals("", RemoteOperationFormatter.truncate("abcdef", 0))
  }
}
