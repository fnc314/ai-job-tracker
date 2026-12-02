package dev.fnc314.aijobtracker.backend.oauth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.UserRecord
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Service orchestrating OAuth authorization code verification, token exchange with upstream
 * identity providers (e.g. Google), and minting Firebase custom tokens.
 */
public object OAuthExchangeService {

    private const val HTTP_CONNECT_TIMEOUT_SECONDS: Long = 10L
    private const val HTTP_SUCCESS_START: Int = 200
    private const val HTTP_SUCCESS_END: Int = 299

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Executes OAuth code exchange or token verification for the specified identity provider.
     *
     * @param request Authentication payload from the client.
     * @param firebaseAuth Instance of [FirebaseAuth] for verifying tokens or minting custom tokens.
     * @return [AuthSession] containing user details and custom token.
     */
    public fun exchange(
        request: AuthExchangeRequest,
        firebaseAuth: FirebaseAuth,
    ): AuthSession {
        val provider = request.provider.lowercase()
        require(provider == "google") { "Unsupported identity provider: ${request.provider}" }

        val authUser = when {
            !request.idToken.isNullOrBlank() -> {
                val decodedToken = firebaseAuth.verifyIdToken(request.idToken)
                val userRecord = firebaseAuth.getUser(decodedToken.uid)
                AuthUser(
                    uid = userRecord.uid,
                    email = userRecord.email,
                    displayName = userRecord.displayName,
                    photoUrl = userRecord.photoUrl,
                )
            }
            !request.code.isNullOrBlank() && !request.redirectUri.isNullOrBlank() -> {
                exchangeGoogleCode(
                    code = request.code,
                    codeVerifier = request.codeVerifier,
                    redirectUri = request.redirectUri,
                    firebaseAuth = firebaseAuth,
                )
            }
            else -> {
                throw IllegalArgumentException("Missing authorization code or idToken with redirectUri")
            }
        }

        val claims = mutableMapOf<String, Any>()
        if (!authUser.email.isNullOrBlank()) {
            claims["email"] = authUser.email
        }
        val customToken = firebaseAuth.createCustomToken(authUser.uid, claims)

        return AuthSession(
            customToken = customToken,
            user = authUser,
        )
    }

    private fun exchangeGoogleCode(
        code: String,
        codeVerifier: String?,
        redirectUri: String,
        firebaseAuth: FirebaseAuth,
    ): AuthUser {
        val idToken = requestGoogleIdToken(code, codeVerifier, redirectUri)
        val claims = decodeGoogleClaims(idToken)
        val googleSub = checkNotNull(claims["sub"]?.jsonPrimitive?.content) {
            "Google id_token missing 'sub' claim"
        }
        val email = claims["email"]?.jsonPrimitive?.content
        val name = claims["name"]?.jsonPrimitive?.content
        val picture = claims["picture"]?.jsonPrimitive?.content
        val userRecord = findOrCreateFirebaseUser(firebaseAuth, googleSub, email, name, picture)

        return AuthUser(
            uid = userRecord.uid,
            email = userRecord.email ?: email,
            displayName = userRecord.displayName ?: name,
            photoUrl = userRecord.photoUrl ?: picture,
        )
    }

    private fun requestGoogleIdToken(
        code: String,
        codeVerifier: String?,
        redirectUri: String,
    ): String {
        val clientId = checkNotNull(
            System.getenv("GOOGLE_OAUTH_DESKTOP_CLIENT_ID")
                ?: System.getenv("GOOGLE_OAUTH_CLIENT_ID")
        ) {
            "Missing GOOGLE_OAUTH_DESKTOP_CLIENT_ID or GOOGLE_OAUTH_CLIENT_ID environment variable"
        }
        val clientSecret = checkNotNull(System.getenv("GOOGLE_OAUTH_CLIENT_SECRET")) {
            "Missing GOOGLE_OAUTH_CLIENT_SECRET environment variable"
        }

        val formData = mutableMapOf(
            "code" to code,
            "client_id" to clientId,
            "redirect_uri" to redirectUri,
            "grant_type" to "authorization_code",
        )
        if (!codeVerifier.isNullOrBlank()) {
            formData["code_verifier"] = codeVerifier
        }
        if (clientSecret.isNotBlank()) {
            formData["client_secret"] = clientSecret
        }

        val bodyString = formData.map { (k, v) ->
            URLEncoder.encode(k, StandardCharsets.UTF_8) + "=" + URLEncoder.encode(v, StandardCharsets.UTF_8)
        }.joinToString("&")

        val client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(HTTP_CONNECT_TIMEOUT_SECONDS))
            .build()
        val httpRequest = HttpRequest.newBuilder()
            .uri(URI.create("https://oauth2.googleapis.com/token"))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(bodyString))
            .build()

        val httpResponse = client.send(httpRequest, HttpResponse.BodyHandlers.ofString())
        check(httpResponse.statusCode() in HTTP_SUCCESS_START..HTTP_SUCCESS_END) {
            "Google token exchange failed: HTTP ${httpResponse.statusCode()} - ${httpResponse.body()}"
        }

        val responseJson = json.parseToJsonElement(httpResponse.body()).jsonObject
        return checkNotNull(responseJson["id_token"]?.jsonPrimitive?.content) {
            "Token response missing id_token"
        }
    }

    private fun decodeGoogleClaims(idToken: String): JsonObject {
        val jwtParts = idToken.split(".")
        require(jwtParts.size >= 2) { "Malformed JWT id_token received from Google" }
        val payloadString = String(Base64.getUrlDecoder().decode(jwtParts[1]), StandardCharsets.UTF_8)
        return json.parseToJsonElement(payloadString).jsonObject
    }

    private fun findOrCreateFirebaseUser(
        firebaseAuth: FirebaseAuth,
        googleSub: String,
        email: String?,
        name: String?,
        picture: String?,
    ): UserRecord {
        val existingByEmail = if (!email.isNullOrBlank()) {
            try {
                firebaseAuth.getUserByEmail(email)
            } catch (e: FirebaseAuthException) {
                System.err.println("Firebase lookup by email failed for '$email': ${e.message}")
                null
            }
        } else {
            null
        }
        if (existingByEmail != null) return existingByEmail

        return try {
            firebaseAuth.getUser(googleSub)
        } catch (e: FirebaseAuthException) {
            System.err.println("Firebase lookup by uid '$googleSub' failed; creating user: ${e.message}")
            val createRequest = UserRecord.CreateRequest()
                .setUid(googleSub)
                .setEmail(email)
                .setDisplayName(name)
                .setPhotoUrl(picture)
                .setEmailVerified(true)
            firebaseAuth.createUser(createRequest)
        }
    }
}
