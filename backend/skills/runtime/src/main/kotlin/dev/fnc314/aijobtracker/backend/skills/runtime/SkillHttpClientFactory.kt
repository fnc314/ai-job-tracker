package dev.fnc314.aijobtracker.backend.skills.runtime

import dev.fnc314.aijobtracker.records.parser.SkillToolJson
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json

/**
 * Factory creating preconfigured Ktor [HttpClient] instances shared across skill tools and
 * portal search adapters.
 */
public object SkillHttpClientFactory {
  private const val DEFAULT_REQUEST_TIMEOUT_MS: Long = 15_000L
  private const val DEFAULT_CONNECT_TIMEOUT_MS: Long = 10_000L
  private const val DEFAULT_MAX_RETRIES: Int = 2
  private const val RETRY_BASE_DELAY_MS: Long = 500L
  private const val RETRY_MAX_DELAY_MS: Long = 4_000L

  /**
   * Default browser-like `User-Agent` header sent on portal HTTP requests.
   */
  public const val DEFAULT_USER_AGENT: String =
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 " +
      "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

  /**
   * Creates an [HttpClient] with JSON content negotiation, timeouts, browser headers, and
   * bounded exponential-backoff retries on HTTP 429/5xx responses.
   *
   * @param engine Optional [HttpClientEngine] override (defaults to Ktor [CIO]).
   * @param requestTimeoutMs Per-request timeout in milliseconds.
   * @param connectTimeoutMs TCP connection timeout in milliseconds.
   * @param maxRetries Maximum retry attempts for 429, 5xx, or transient exceptions.
   * @return Configured [HttpClient] instance.
   */
  public fun create(
    engine: HttpClientEngine? = null,
    requestTimeoutMs: Long = DEFAULT_REQUEST_TIMEOUT_MS,
    connectTimeoutMs: Long = DEFAULT_CONNECT_TIMEOUT_MS,
    maxRetries: Int = DEFAULT_MAX_RETRIES,
  ): HttpClient {
    val resolvedEngine = engine ?: CIO.create()
    return HttpClient(resolvedEngine) {
      install(DefaultRequest) {
        header(HttpHeaders.UserAgent, DEFAULT_USER_AGENT)
      }
      install(ContentNegotiation) {
        json(SkillToolJson)
      }
      install(HttpTimeout) {
        requestTimeoutMillis = requestTimeoutMs
        connectTimeoutMillis = connectTimeoutMs
      }
      install(HttpRequestRetry) {
        this.maxRetries = maxRetries
        retryOnExceptionIf(maxRetries = maxRetries) { _, cause ->
          cause is java.io.IOException
        }
        retryIf(maxRetries = maxRetries) { _, response ->
          response.status == HttpStatusCode.TooManyRequests ||
            response.status.value in HTTP_SERVER_ERROR_START..HTTP_SERVER_ERROR_END
        }
        exponentialDelay(baseDelayMs = RETRY_BASE_DELAY_MS, maxDelayMs = RETRY_MAX_DELAY_MS)
      }
    }
  }

  private const val HTTP_SERVER_ERROR_START: Int = 500
  private const val HTTP_SERVER_ERROR_END: Int = 599
}
