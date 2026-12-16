package dev.fnc314.aijobtracker.frontend.features.signin.data

import dev.fnc314.aijobtracker.frontend.core.auth.model.UserAccount
import dev.fnc314.aijobtracker.frontend.core.network.RemoteNetworkConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.awt.Desktop
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** Request payload sent to the backend OAuth token-exchange endpoint during desktop sign-in. */
@Serializable
private data class AuthExchangePayload(
  /** OAuth provider identifier (for example `"google"`). */
  internal val provider: String = "google",
  /** Authorization code returned by the OAuth redirect callback. */
  internal val code: String,
  /** PKCE code verifier paired with the initial authorization request. */
  internal val codeVerifier: String,
  /** Loopback redirect URI used during the OAuth exchange. */
  internal val redirectUri: String,
)

/** Desktop JVM [PlatformSignInHandler] using loopback PKCE OAuth and OS keychain storage. */
internal actual class PlatformSignInHandler {
  private val credentialStore by lazy { KeychainCredentialStore() }
  private val json = Json { ignoreUnknownKeys = true }
  private val httpClient by lazy { HttpClient(CIO) }

  /** Runs desktop OAuth PKCE sign-in via the system browser or returns the stored session. */
  internal actual suspend fun signIn(): Result<UserAccount> = runCatching {
    val existingSession = credentialStore.loadSession()
    if (existingSession != null) {
      return@runCatching existingSession.user
    }

    val codeVerifier = PkceUtil.generateCodeVerifier()
    val codeChallenge = PkceUtil.generateCodeChallenge(codeVerifier)
    val state = PkceUtil.generateState()

    val server = DesktopOAuthServer()
    val port = server.start()
    val redirectUri = "http://127.0.0.1:$port/callback"
    val authUrl = buildGoogleAuthUrl(redirectUri = redirectUri, codeChallenge = codeChallenge, state = state)

    try {
      openSystemBrowser(authUrl)
      val code = awaitOAuthCallback(server = server, expectedState = state)
      val (user, customToken) = exchangeCodeForUser(
        code = code,
        codeVerifier = codeVerifier,
        redirectUri = redirectUri,
      )
      credentialStore.saveSession(StoredSession(user = user, customToken = customToken))
      user
    } finally {
      server.stop()
    }
  }

  private fun buildGoogleAuthUrl(
    redirectUri: String,
    codeChallenge: String,
    state: String,
  ): String {
    val clientId = System.getenv("GOOGLE_OAUTH_DESKTOP_CLIENT_ID")
      ?: System.getenv("GOOGLE_OAUTH_CLIENT_ID")
      ?: error("Missing GOOGLE_OAUTH_DESKTOP_CLIENT_ID or GOOGLE_OAUTH_CLIENT_ID environment variable")
    return StringBuilder("https://accounts.google.com/o/oauth2/v2/auth")
      .append("?client_id=").append(URLEncoder.encode(clientId, StandardCharsets.UTF_8))
      .append("&redirect_uri=").append(URLEncoder.encode(redirectUri, StandardCharsets.UTF_8))
      .append("&response_type=code")
      .append("&scope=").append(URLEncoder.encode("openid email profile", StandardCharsets.UTF_8))
      .append("&code_challenge=").append(URLEncoder.encode(codeChallenge, StandardCharsets.UTF_8))
      .append("&code_challenge_method=S256")
      .append("&state=").append(URLEncoder.encode(state, StandardCharsets.UTF_8))
      .append("&access_type=offline")
      .append("&prompt=consent")
      .toString()
  }

  private fun openSystemBrowser(authUrl: String) {
    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
      Desktop.getDesktop().browse(URI(authUrl))
      return
    }
    val os = System.getProperty("os.name")?.lowercase() ?: ""
    when {
      os.contains("mac") -> ProcessBuilder("open", authUrl).start()
      os.contains("linux") -> ProcessBuilder("xdg-open", authUrl).start()
      os.contains("windows") -> ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", authUrl).start()
      else -> throw UnsupportedOperationException("Unable to open browser on this platform")
    }
  }

  private suspend fun awaitOAuthCallback(server: DesktopOAuthServer, expectedState: String): String {
    val callbackResult = withTimeout(OAUTH_CALLBACK_TIMEOUT_MS) {
      server.callbackDeferred.await()
    }
    callbackResult.error?.let { error("Google OAuth authentication error: $it") }
    val code = checkNotNull(callbackResult.code) { "Authorization code missing in OAuth callback" }
    check(callbackResult.state == expectedState) { "Invalid OAuth state parameter returned" }
    return code
  }

  private suspend fun exchangeCodeForUser(
    code: String,
    codeVerifier: String,
    redirectUri: String,
  ): Pair<UserAccount, String?> {
    val endpoint = "${RemoteNetworkConfig.baseUrl}/api/auth/sign-in"
    val requestPayload = AuthExchangePayload(
      provider = "google",
      code = code,
      codeVerifier = codeVerifier,
      redirectUri = redirectUri,
    )

    val httpResponse = httpClient.post(endpoint) {
      contentType(ContentType.Application.Json)
      RemoteNetworkConfig.apiKey?.takeIf { it.isNotBlank() }?.let { key ->
        header(RemoteNetworkConfig.API_KEY_HEADER, key)
      }
      setBody(json.encodeToString(requestPayload))
    }

    val responseBody = httpResponse.bodyAsText()
    check(httpResponse.status.isSuccess()) {
      "Backend auth exchange failed (${httpResponse.status.value}): $responseBody"
    }

    val responseJson = json.parseToJsonElement(responseBody).jsonObject
    val status = responseJson["status"]?.jsonPrimitive?.content ?: "SUCCESS"
    check(status == "SUCCESS") {
      responseJson["message"]?.jsonPrimitive?.content ?: "Authentication failed"
    }

    val userJson = checkNotNull(responseJson["user"]?.jsonObject) { "Backend response missing user object" }
    val customToken = responseJson["customToken"]?.jsonPrimitive?.content

    val user = UserAccount(
      uid = userJson["uid"]?.jsonPrimitive?.content ?: "",
      email = userJson["email"]?.jsonPrimitive?.content,
      displayName = userJson["displayName"]?.jsonPrimitive?.content,
      photoUrl = userJson["photoUrl"]?.jsonPrimitive?.content,
    )
    return user to customToken
  }

  /** Loads the currently persisted desktop [UserAccount], or returns `null` if none exists. */
  internal actual suspend fun getCurrentUser(): UserAccount? = credentialStore.loadSession()?.user

  /** Clears the persisted desktop authentication session. */
  internal actual suspend fun signOut(): Result<Unit> = runCatching {
    credentialStore.clearSession()
  }

  private companion object {
    private const val OAUTH_CALLBACK_TIMEOUT_MS: Long = 120_000L
  }
}

/** Creates a JVM desktop [PlatformSignInHandler] instance. */
internal actual fun createPlatformSignInHandler(): PlatformSignInHandler = PlatformSignInHandler()
