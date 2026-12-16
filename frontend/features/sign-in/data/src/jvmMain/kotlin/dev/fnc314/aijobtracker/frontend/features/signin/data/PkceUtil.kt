package dev.fnc314.aijobtracker.frontend.features.signin.data

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** Utilities for generating OAuth 2.0 PKCE code verifiers, challenges, and CSRF state tokens. */
internal object PkceUtil {
  private const val CODE_VERIFIER_BYTE_LENGTH: Int = 64
  private const val STATE_BYTE_LENGTH: Int = 32

  private val secureRandom = SecureRandom()

  /** Generates a URL-safe Base64-encoded random PKCE code verifier. */
  internal fun generateCodeVerifier(): String {
    val bytes = ByteArray(CODE_VERIFIER_BYTE_LENGTH)
    secureRandom.nextBytes(bytes)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
  }

  /** Computes the S256 PKCE code challenge derived from [codeVerifier]. */
  internal fun generateCodeChallenge(codeVerifier: String): String {
    val bytes = codeVerifier.toByteArray(StandardCharsets.US_ASCII)
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
  }

  /** Generates a URL-safe Base64-encoded random OAuth state parameter. */
  internal fun generateState(): String {
    val bytes = ByteArray(STATE_BYTE_LENGTH)
    secureRandom.nextBytes(bytes)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
  }
}
