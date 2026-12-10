package dev.fnc314.aijobtracker.backend.service

import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SubmissionEmailValidatorTest {
  private val submittedAt = Instant.parse("2025-05-15T12:00:00Z")

  @Test
  fun `given confirmation email at either seventy two hour boundary when validating then submissions are verified`() {
    val applications = listOf(
      application(
        id = "direct-link",
        messageId = "message-direct",
        submittedAt = submittedAt,
      ),
      application(
        id = "application-link",
        submittedAt = submittedAt,
      ),
    )
    val emails = listOf(
      email(
        id = "message-direct",
        applicationId = "direct-link",
        receivedAt = submittedAt.plus(Duration.ofHours(72)),
      ),
      email(
        id = "message-application",
        applicationId = "application-link",
        receivedAt = submittedAt.minus(Duration.ofHours(72)),
      ),
    )

    val result = SubmissionEmailValidator.validate(applications, emails)

    assertEquals(2, result.verifiedSubmissionCount)
    assertTrue(result.unverifiedSubmissionIds.isEmpty())
    assertTrue(result.timestampMismatchIds.isEmpty())
  }

  @Test
  fun `given no matching confirmation email when validating then submission id is unverified`() {
    val result = SubmissionEmailValidator.validate(
      applications = listOf(application("no-email", submittedAt = submittedAt)),
      emails = listOf(
        mapOf(
          "id" to "unrelated",
          "applicationId" to "another-application",
          "status" to "REJECTION",
          "receivedAt" to submittedAt.toString(),
        ),
      ),
    )

    assertEquals(0, result.verifiedSubmissionCount)
    assertEquals(listOf("no-email"), result.unverifiedSubmissionIds)
    assertTrue(result.timestampMismatchIds.isEmpty())
  }

  @Test
  fun `given confirmation email outside seventy two hours when validating then submission is a timestamp mismatch`() {
    val application = application("late-confirmation", submittedAt = submittedAt)
    val email = email(
      id = "late-message",
      applicationId = "late-confirmation",
      receivedAt = submittedAt.plus(Duration.ofHours(72)).plusNanos(1),
    )

    val result = SubmissionEmailValidator.validate(listOf(application), listOf(email))

    assertEquals(0, result.verifiedSubmissionCount)
    assertTrue(result.unverifiedSubmissionIds.isEmpty())
    assertEquals(listOf("late-confirmation"), result.timestampMismatchIds)
  }

  @Test
  fun `given an explicitly linked email but no submitted timestamp when validating then timestamp is mismatched`() {
    val application = mapOf(
      "id" to "missing-timestamp",
      "status" to "OFFER",
      "date" to submittedAt.toString(),
      "submissionConfirmation" to mapOf(
        "isConfirmed" to true,
        "confirmationEmailMessageId" to "confirmation-message",
      ),
    )
    val email = email(
      id = "confirmation-message",
      applicationId = "missing-timestamp",
      receivedAt = submittedAt,
    )

    val result = SubmissionEmailValidator.validate(listOf(application), listOf(email))

    assertEquals(0, result.verifiedSubmissionCount)
    assertEquals(listOf("missing-timestamp"), result.timestampMismatchIds)
    assertTrue(result.unverifiedSubmissionIds.isEmpty())
  }

  @Test
  fun `given draft and unsubstantiated post submission records when validating then they are excluded`() {
    val applications = listOf(
      mapOf(
        "id" to "draft",
        "status" to "DRAFTED",
        "submittedAt" to submittedAt.toString(),
        "emailMessageId" to "draft-email",
      ),
      mapOf(
        "id" to "unsubstantiated-interview",
        "status" to "INTERVIEWING",
        "date" to submittedAt.toString(),
        "emailMessageId" to "interview-email",
      ),
    )
    val emails = listOf(
      email("draft-email", "draft", submittedAt),
      email("interview-email", "unsubstantiated-interview", submittedAt),
    )

    val result = SubmissionEmailValidator.validate(applications, emails)

    assertEquals(0, result.verifiedSubmissionCount)
    assertTrue(result.unverifiedSubmissionIds.isEmpty())
    assertTrue(result.timestampMismatchIds.isEmpty())
  }

  @Test
  fun `given custom validation window when confirmation is beyond it then timestamp mismatch is returned`() {
    val application = application("custom-window", submittedAt = submittedAt)
    val email = email(
      id = "custom-message",
      applicationId = "custom-window",
      receivedAt = submittedAt.plus(Duration.ofHours(2)),
    )

    val result = SubmissionEmailValidator.validate(
      listOf(application),
      listOf(email),
      window = Duration.ofHours(1),
    )

    assertEquals(listOf("custom-window"), result.timestampMismatchIds)
  }

  private fun application(
    id: String,
    messageId: String? = null,
    submittedAt: Instant,
  ): Map<String, Any?> = buildMap {
    put("id", id)
    put("status", "SUBMITTED")
    put("companyId", "example-company")
    put("submittedAt", submittedAt.toString())
    if (messageId != null) {
      put("submissionConfirmation", mapOf("confirmationEmailMessageId" to messageId))
    }
  }

  private fun email(
    id: String,
    applicationId: String,
    receivedAt: Instant,
  ): Map<String, Any?> = mapOf(
    "id" to id,
    "applicationId" to applicationId,
    "companyId" to "example-company",
    "status" to "ACKNOWLEDGEMENT",
    "receivedAt" to receivedAt.toString(),
  )
}
