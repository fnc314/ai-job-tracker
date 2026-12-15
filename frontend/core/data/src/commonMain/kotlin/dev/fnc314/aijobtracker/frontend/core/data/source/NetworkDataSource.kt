package dev.fnc314.aijobtracker.frontend.core.data.source

import io.ktor.client.HttpClient

/**
 * HTTP client abstraction for remote REST queries and cloud function invocations.
 */
public interface NetworkDataSource {
  /** Configured Ktor [HttpClient] instance with JSON content negotiation. */
  public val client: HttpClient

  /**
   * Executes an asynchronous HTTP GET request, returning the body text.
   *
   * @param url Fully-qualified HTTP/HTTPS endpoint URL.
   * @param headers Optional HTTP headers to include in the request.
   * @return Response body as a string.
   */
  public suspend fun get(url: String, headers: Map<String, String> = emptyMap()): String

  /**
   * Executes an asynchronous HTTP GET request, returning the response body as raw bytes.
   *
   * @param url Fully-qualified HTTP/HTTPS endpoint URL.
   * @param headers Optional HTTP headers to include in the request.
   * @return Response body as a byte array without text decoding.
   */
  public suspend fun getBytes(url: String, headers: Map<String, String> = emptyMap()): ByteArray

  /**
   * Executes an asynchronous HTTP POST request with a JSON body and custom headers, returning the response body text.
   *
   * @param url Fully-qualified HTTP/HTTPS endpoint URL.
   * @param jsonBody Serialized JSON string payload.
   * @param headers Optional HTTP headers to include in the request.
   * @return Response body as a string.
   */
  public suspend fun postJson(
    url: String,
    jsonBody: String,
    headers: Map<String, String> = emptyMap(),
  ): String
}

