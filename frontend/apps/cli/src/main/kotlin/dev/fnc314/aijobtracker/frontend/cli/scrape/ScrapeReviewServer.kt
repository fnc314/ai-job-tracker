package dev.fnc314.aijobtracker.frontend.cli.scrape

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.Executors

/**
 * Loopback-only HTTP server serving the tracked HTML template and the latest current-run JSON report.
 */
public class ScrapeReviewServer(
  private val service: ScrapeReviewService,
  private val jsonFile: File,
  private val htmlFile: File,
  private val port: Int = DEFAULT_PORT,
) {
  private val json: Json = Json {
    prettyPrint = false
    encodeDefaults = true
    ignoreUnknownKeys = true
  }

  private val mutationLock: Any = Any()
  private var server: HttpServer? = null

  /**
   * Starts the localhost HTTP server and returns the bound URL (e.g. `http://127.0.0.1:4173/`).
   *
   * @return Base URL where the review page is listening.
   */
  public fun start(): String {
    val address = InetSocketAddress(InetAddress.getByName(LOOPBACK_HOST), port)
    val httpServer = HttpServer.create(address, 0)
    httpServer.executor = Executors.newFixedThreadPool(THREAD_POOL_SIZE)
    httpServer.createContext("/") { exchange -> handleRequest(exchange) }
    httpServer.start()
    server = httpServer
    val boundPort = httpServer.address.port
    return "http://$LOOPBACK_HOST:$boundPort/"
  }

  /**
   * Stops the localhost HTTP server cleanly.
   */
  public fun stop() {
    server?.stop(0)
    server = null
  }

  private fun handleRequest(exchange: HttpExchange) {
    try {
      if (!isLocalOrigin(exchange)) {
        sendJson(exchange, HTTP_FORBIDDEN, """{"error":"Origin not permitted"}""")
        return
      }
      dispatchRoute(exchange)
    } catch (ex: IllegalStateException) {
      sendJson(exchange, HTTP_BAD_REQUEST, errorJson(ex.message ?: "Request failed"))
    } catch (ex: IllegalArgumentException) {
      sendJson(exchange, HTTP_BAD_REQUEST, errorJson(ex.message ?: "Invalid request"))
    } catch (ex: SerializationException) {
      sendJson(exchange, HTTP_BAD_REQUEST, errorJson(ex.message ?: "Malformed JSON"))
    } catch (ex: IOException) {
      sendJson(exchange, HTTP_INTERNAL_ERROR, errorJson(ex.message ?: "I/O failure"))
    } finally {
      exchange.close()
    }
  }

  private fun dispatchRoute(exchange: HttpExchange) {
    val path = exchange.requestURI.path
    val method = exchange.requestMethod.uppercase()
    when {
      method == "GET" && isHtmlPath(path) -> serveHtmlTemplate(exchange)
      method == "GET" && isJsonDataPath(path) -> serveFile(exchange, jsonFile, CONTENT_TYPE_JSON)
      method == "GET" && path == "/api/scrape/health" -> handleHealth(exchange)
      method == "POST" && path == "/api/scrape/refresh" -> handleRefresh(exchange)
      method == "POST" && path == "/api/scrape/update" -> handleUpdate(exchange)
      else -> sendJson(exchange, HTTP_NOT_FOUND, """{"error":"Not found"}""")
    }
  }

  private fun isHtmlPath(path: String): Boolean = path == "/" || path == "/index.html" || path == "/${htmlFile.name}"

  private fun isJsonDataPath(path: String): Boolean = path == "/${jsonFile.name}" || path == "/api/scrape/data"

  private fun handleHealth(exchange: HttpExchange) {
    val boundPort = server?.address?.port ?: port
    val body = """{"ok":true,"mode":"live","port":$boundPort,"jsonFile":"${jsonFile.name}"}"""
    sendJson(exchange, HTTP_OK, body)
  }

  private fun handleRefresh(exchange: HttpExchange) {
    if (!jsonFile.exists()) {
      sendJson(exchange, HTTP_NOT_FOUND, errorJson("No scrape report JSON exists yet"))
      return
    }
    sendJson(exchange, HTTP_OK, jsonFile.readText(Charsets.UTF_8))
  }

  private fun handleUpdate(exchange: HttpExchange) {
    val rawBody = exchange.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }.trim()
    if (rawBody.isEmpty()) {
      sendJson(exchange, HTTP_BAD_REQUEST, errorJson("Empty request body"))
      return
    }
    val items = parseUpdateItems(rawBody)
    if (items.isEmpty()) {
      sendJson(exchange, HTTP_BAD_REQUEST, errorJson("No update items provided"))
      return
    }
    val response = synchronized(mutationLock) {
      service.updatePostings(items, jsonFile = jsonFile, htmlFile = htmlFile, rewriteFiles = true)
    }
    sendJson(exchange, HTTP_OK, json.encodeToString(response))
  }

  private fun parseUpdateItems(rawBody: String): List<ScrapeReviewUpdateItem> {
    val element = json.parseToJsonElement(rawBody).jsonObject
    return if ("items" in element) {
      json.decodeFromString(ScrapeReviewUpdateBatchRequest.serializer(), rawBody).items
    } else {
      listOf(json.decodeFromString(ScrapeReviewUpdateItem.serializer(), rawBody))
    }
  }

  private fun isLocalOrigin(exchange: HttpExchange): Boolean {
    val origin = exchange.requestHeaders.getFirst("Origin")?.trim().orEmpty()
    if (origin.isEmpty() || origin == "null") return true
    return origin.startsWith("http://127.0.0.1:") ||
      origin.startsWith("http://localhost:") ||
      origin == "http://127.0.0.1" ||
      origin == "http://localhost"
  }

  private fun serveFile(
    exchange: HttpExchange,
    file: File,
    contentType: String,
  ) {
    if (!file.exists()) {
      sendJson(exchange, HTTP_NOT_FOUND, errorJson("File ${file.name} does not exist yet"))
      return
    }
    val bytes = file.readBytes()
    exchange.responseHeaders.set("Content-Type", contentType)
    exchange.responseHeaders.set("Cache-Control", "no-store")
    exchange.sendResponseHeaders(HTTP_OK, bytes.size.toLong())
    exchange.responseBody.use { it.write(bytes) }
  }

  private fun serveHtmlTemplate(exchange: HttpExchange) {
    val bytes = service.loadHtmlTemplate().toByteArray(Charsets.UTF_8)
    exchange.responseHeaders.set("Content-Type", CONTENT_TYPE_HTML)
    exchange.responseHeaders.set("Cache-Control", "no-store")
    exchange.sendResponseHeaders(HTTP_OK, bytes.size.toLong())
    exchange.responseBody.use { it.write(bytes) }
  }

  private fun sendJson(
    exchange: HttpExchange,
    status: Int,
    body: String,
  ) {
    val bytes = body.toByteArray(Charsets.UTF_8)
    exchange.responseHeaders.set("Content-Type", CONTENT_TYPE_JSON)
    exchange.responseHeaders.set("Cache-Control", "no-store")
    exchange.sendResponseHeaders(status, bytes.size.toLong())
    exchange.responseBody.use { it.write(bytes) }
  }

  private fun errorJson(message: String): String {
    val escaped = message
      .replace("\\", "\\\\")
      .replace("\"", "\\\"")
      .replace("\n", " ")
    return """{"error":"$escaped"}"""
  }

  /** Server defaults and HTTP status constants. */
  public companion object {
    /** Default loopback port for `mise run scrape:serve`. */
    public const val DEFAULT_PORT: Int = 4173

    private const val LOOPBACK_HOST: String = "127.0.0.1"
    private const val THREAD_POOL_SIZE: Int = 4
    private const val CONTENT_TYPE_HTML: String = "text/html; charset=utf-8"
    private const val CONTENT_TYPE_JSON: String = "application/json; charset=utf-8"
    private const val HTTP_OK: Int = 200
    private const val HTTP_BAD_REQUEST: Int = 400
    private const val HTTP_FORBIDDEN: Int = 403
    private const val HTTP_NOT_FOUND: Int = 404
    private const val HTTP_INTERNAL_ERROR: Int = 500
  }
}
