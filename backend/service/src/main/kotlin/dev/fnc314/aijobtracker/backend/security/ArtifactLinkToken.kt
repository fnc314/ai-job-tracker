package dev.fnc314.aijobtracker.backend.security

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

internal object ArtifactLinkToken {
  internal const val LIFETIME_SECONDS: Long = 300L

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

  internal fun isValid(
    url: String,
    expiresAt: String,
    signature: String,
    secret: String,
    now: Long,
  ): Boolean {
    val expiry = expiresAt.toLongOrNull() ?: return false
    if (expiry <= now || expiry > now + LIFETIME_SECONDS) return false
    val expected = sign(url, expiry, secret).toByteArray(StandardCharsets.US_ASCII)
    val actual = signature.toByteArray(StandardCharsets.US_ASCII)
    return MessageDigest.isEqual(expected, actual)
  }
}
