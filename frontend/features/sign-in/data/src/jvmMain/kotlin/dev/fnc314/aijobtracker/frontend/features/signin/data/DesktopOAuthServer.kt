package dev.fnc314.aijobtracker.frontend.features.signin.data

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpHandler
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CompletableDeferred
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/** Embedded loopback HTTP server capturing OAuth redirect callbacks on desktop JVM. */
internal class DesktopOAuthServer {
  private var server: HttpServer? = null

  /** Deferred completed when the browser invokes the `/callback` endpoint. */
  internal val callbackDeferred: CompletableDeferred<OAuthCallbackResult> =
    CompletableDeferred<OAuthCallbackResult>()

  /** Query parameters extracted from the OAuth redirect callback. */
  internal data class OAuthCallbackResult(
    /** Authorization code returned by the OAuth provider, if present. */
    internal val code: String?,
    /** CSRF protection state token echoed back by the OAuth provider. */
    internal val state: String?,
    /** Error code returned by the OAuth provider if authorization failed. */
    internal val error: String?,
  )

  /** Starts the loopback HTTP server on an ephemeral port and returns the bound port number. */
  internal fun start(): Int {
    val httpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    httpServer.createContext("/callback", CallbackHandler())
    httpServer.executor = null
    httpServer.start()
    this.server = httpServer
    return httpServer.address.port
  }

  /** Stops the embedded HTTP server and releases its bound socket. */
  internal fun stop() {
    server?.stop(1)
    server = null
  }

  private inner class CallbackHandler : HttpHandler {
    override fun handle(exchange: HttpExchange) {
      val params = parseQueryParams(exchange.requestURI.query)
      val code = params["code"]
      val state = params["state"]
      val error = params["error"]

      val htmlResponse = if (code != null) {
        buildSuccessHtml()
      } else {
        buildFailureHtml(error)
      }
      sendHtmlResponse(exchange, htmlResponse)

      callbackDeferred.complete(OAuthCallbackResult(code = code, state = state, error = error))
    }

    private fun parseQueryParams(query: String?): Map<String, String> = query.orEmpty().split("&").associate { pair ->
      val parts = pair.split("=", limit = 2)
      val key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8)
      val value = if (parts.size > 1) {
        URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
      } else {
        ""
      }
      key to value
    }

    private fun buildSuccessHtml(): String =
      """
            <!DOCTYPE html>
            <html>
            <head>
                <title>Authentication Successful</title>
                <style>
                    body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; display: flex; justify-content: center; align-items: center; height: 100vh; margin: 0; background: #0f172a; color: #f8fafc; }
                    .card { background: #1e293b; padding: 2.5rem; border-radius: 1rem; box-shadow: 0 10px 25px rgba(0,0,0,0.5); text-align: center; max-width: 400px; }
                    h1 { color: #38bdf8; margin-top: 0; }
                    p { color: #94a3b8; line-height: 1.5; }
                </style>
            </head>
            <body>
                <div class="card">
                    <h1>Authentication Successful</h1>
                    <p>You have signed in to AI Job Tracker. You may safely close this browser window and return to the application.</p>
                </div>
            </body>
            </html>
      """.trimIndent()

    private fun buildFailureHtml(error: String?): String =
      """
            <!DOCTYPE html>
            <html>
            <head>
                <title>Authentication Failed</title>
                <style>
                    body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; display: flex; justify-content: center; align-items: center; height: 100vh; margin: 0; background: #0f172a; color: #f8fafc; }
                    .card { background: #1e293b; padding: 2.5rem; border-radius: 1rem; box-shadow: 0 10px 25px rgba(0,0,0,0.5); text-align: center; max-width: 400px; }
                    h1 { color: #f87171; margin-top: 0; }
                    p { color: #94a3b8; line-height: 1.5; }
                </style>
            </head>
            <body>
                <div class="card">
                    <h1>Sign-In Failed</h1>
                    <p>${error ?: "Unknown authentication error occurred."}</p>
                </div>
            </body>
            </html>
      """.trimIndent()

    private fun sendHtmlResponse(exchange: HttpExchange, htmlResponse: String) {
      val responseBytes = htmlResponse.toByteArray(StandardCharsets.UTF_8)
      exchange.responseHeaders.set("Content-Type", "text/html; charset=UTF-8")
      exchange.sendResponseHeaders(HTTP_OK_STATUS, responseBytes.size.toLong())
      val os: OutputStream = exchange.responseBody
      os.write(responseBytes)
      os.close()
    }
  }

  private companion object {
    private const val HTTP_OK_STATUS: Int = 200
  }
}
