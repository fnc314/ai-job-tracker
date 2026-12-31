package dev.fnc314.aijobtracker.backend.security

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Signs and validates short-lived HMAC-SHA256 tokens authorizing GCS artifact downloads. */
internal object ArtifactLinkToken {
  /** Maximum validity window (in seconds) for signed artifact download links. */
  internal const val LIFETIME_SECONDS: Long = 300L

  /** Computes a URL-safe Base64 HMAC-SHA256 signature for [url] expiring at [expiresAt] using [secret]. */
  internal fun sign(
    url: String,
    expiresAt: Long,
    secret: String,
  ): String {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
    val payload = "$url\n$expiresAt".toByteArray(StandardCharsets.UTF_8)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(payload))
  }

  /** Verifies that [signature] matches [url] and [expiresAt] within [LIFETIME_SECONDS] of [now]. */
  internal fun isValid(
    url: String,
    expiresAt: String,
    signature: String,
    secret: String,
    now: Long,
  ): Boolean {
    val expiry = expiresAt.toLongOrNull() ?: return false
    if (expiry <= now || expiry > now + LIFETIME_SECONDS) {
      return false
    }
    val expected = sign(url, expiry, secret).toByteArray(StandardCharsets.US_ASCII)
    val actual = signature.toByteArray(StandardCharsets.US_ASCII)
    return MessageDigest.isEqual(expected, actual)
  }
}
