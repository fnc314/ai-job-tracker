package dev.fnc314.aijobtracker.frontend.cli.commands

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Fetches bounded pages of messages from Composio's Gmail tool. */
internal object ComposioEmailPagination {
  private const val PAGE_SIZE = 50

  /**
   * Fetches messages using a callback that executes one Composio page request.
   *
   * @param request Base request fields shared by all pages.
   * @param maxResults Maximum total number of messages to return.
   * @param fetchPage Executes one page request and returns its decoded JSON response.
   * @return The messages returned by the fetched page(s), limited to [maxResults].
   */
  public fun fetchMessages(
    request: JsonObject,
    maxResults: Int,
    fetchPage: (JsonObject) -> JsonElement,
  ): JsonArray {
    require(maxResults >= 0) { "maxResults must not be negative" }
    if (maxResults == 0) {
      return JsonArray(emptyList())
    }

    val baseRequest = request - "page_token"
    val messages = mutableListOf<JsonElement>()
    val seenTokens = mutableSetOf<String>()
    var pageToken: String? = null
    var hasNextPage = true

    while (messages.size < maxResults && hasNextPage) {
      val remaining = maxResults - messages.size
      val requestFields = baseRequest + ("max_results" to JsonPrimitive(minOf(PAGE_SIZE, remaining)))
      val pageRequest = pageToken?.let { requestFields + ("page_token" to JsonPrimitive(it)) } ?: requestFields
      val response = fetchPage(JsonObject(pageRequest))
      messages += extractMessages(response).take(remaining)

      val nextPageToken = extractNextPageToken(response)?.takeIf(String::isNotBlank)
      hasNextPage = nextPageToken != null && seenTokens.add(nextPageToken)
      if (hasNextPage) {
        pageToken = nextPageToken
      }
    }

    return JsonArray(messages)
  }

  private fun extractMessages(response: JsonElement): JsonArray = when (response) {
    is JsonObject -> response["messages"]?.jsonArray ?: response["data"]?.jsonObject?.get("messages")?.jsonArray
    is JsonArray -> response
    else -> null
  } ?: JsonArray(emptyList())

  private fun extractNextPageToken(response: JsonElement): String? {
    val responseObject = response as? JsonObject ?: return null
    val dataObject = responseObject["data"] as? JsonObject
    return responseObject["nextPageToken"]?.jsonPrimitive?.contentOrNull
      ?: responseObject["next_page_token"]?.jsonPrimitive?.contentOrNull
      ?: dataObject?.get("nextPageToken")?.jsonPrimitive?.contentOrNull
      ?: dataObject?.get("next_page_token")?.jsonPrimitive?.contentOrNull
  }
}
