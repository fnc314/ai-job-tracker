package dev.fnc314.aijobtracker.backend.security

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class ArtifactLinkTokenTest {

  @Test
  fun `given a signed artifact URL before expiration when validating then accept only the matching URL`() {
    val url = "gs://assets-bucket/artifacts/app/cv.pdf"
    val secret = "test-secret"
    val now = 1_000L
    val expiresAt = now + ArtifactLinkToken.LIFETIME_SECONDS
    val signature = ArtifactLinkToken.sign(url, expiresAt, secret)

    assertTrue(ArtifactLinkToken.isValid(url, expiresAt.toString(), signature, secret, now))
    assertFalse(ArtifactLinkToken.isValid("gs://assets-bucket/other.pdf", expiresAt.toString(), signature, secret, now))
  }

  @Test
  fun `given an expired or overlong artifact URL when validating then reject it`() {
    val url = "gs://assets-bucket/artifacts/app/cv.pdf"
    val secret = "test-secret"
    val now = 1_000L
    val expiredAt = now
    val overlongExpiry = now + ArtifactLinkToken.LIFETIME_SECONDS + 1

    assertFalse(
      ArtifactLinkToken.isValid(
        url,
        expiredAt.toString(),
        ArtifactLinkToken.sign(url, expiredAt, secret),
        secret,
        now,
      ),
    )
    assertFalse(
      ArtifactLinkToken.isValid(
        url,
        overlongExpiry.toString(),
        ArtifactLinkToken.sign(url, overlongExpiry, secret),
        secret,
        now,
      ),
    )
  }
}
