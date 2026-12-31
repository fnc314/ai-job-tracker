package dev.fnc314.aijobtracker.backend.service

import dev.fnc314.aijobtracker.records.SubmissionVerificationStatus
import java.time.Duration
import java.time.Instant
import java.util.Locale

/**
 * Cross-checks qualifying application submissions against confirmation emails within a tolerance window.
 */
internal object SubmissionEmailValidator {
  private const val DEFAULT_WINDOW_HOURS = 72L
  private val defaultWindow: Duration = Duration.ofHours(DEFAULT_WINDOW_HOURS)
  private val confirmationStatuses = setOf("ACKNOWLEDGEMENT", "CONFIRMATION", "SUBMISSION_CONFIRMATION")
  private val confirmationPhrases = listOf(
    "application received",
    "application confirmation",
    "thank you for applying",
    "successfully applied",
  )

  /** Validates submission confirmation emails for [applications] against [emails] within [window]. */
  internal fun validate(
    applications: List<Map<String, Any?>>,
    emails: List<Map<String, Any?>>,
    window: Duration = defaultWindow,
  ): SubmissionEmailValidationResult {
    require(!window.isNegative) { "Verification window must not be negative" }

    val unverifiedIds = mutableListOf<String>()
    val mismatchIds = mutableListOf<String>()
    var verifiedCount = 0

    for (application in applications.filter(ApplicationEligibilityEvaluator::isQualifyingSubmission)) {
      val applicationId = applicationId(application) ?: continue
      val submittedAt = ApplicationEligibilityEvaluator.explicitSubmissionInstant(application)
      val confirmationEmails = matchingConfirmationEmails(application, applicationId, emails)
      val status = when {
        confirmationEmails.isEmpty() -> SubmissionVerificationStatus.UNVERIFIED_NO_EMAIL

        submittedAt == null -> SubmissionVerificationStatus.TIMESTAMP_MISMATCH

        confirmationEmails.any { email ->
          receivedAt(email)?.let { isWithinWindow(submittedAt, it, window) } == true
        } -> SubmissionVerificationStatus.VERIFIED_BY_EMAIL

        else -> SubmissionVerificationStatus.TIMESTAMP_MISMATCH
      }

      when (status) {
        SubmissionVerificationStatus.VERIFIED_BY_EMAIL -> verifiedCount++

        SubmissionVerificationStatus.UNVERIFIED_NO_EMAIL -> unverifiedIds.add(applicationId)

        SubmissionVerificationStatus.TIMESTAMP_MISMATCH -> mismatchIds.add(applicationId)

        SubmissionVerificationStatus.SUBMISSION_VERIFICATION_STATUS_UNSPECIFIED,
        SubmissionVerificationStatus.UNRECOGNIZED,
        -> Unit
      }
    }

    return SubmissionEmailValidationResult(
      verifiedSubmissionCount = verifiedCount,
      unverifiedSubmissionIds = unverifiedIds,
      timestampMismatchIds = mismatchIds,
    )
  }

  private fun matchingConfirmationEmails(
    application: Map<String, Any?>,
    applicationId: String,
    emails: List<Map<String, Any?>>,
  ): List<Map<String, Any?>> {
    val confirmation = application["submissionConfirmation"] as? Map<*, *>
    val linkedMessageIds = buildSet {
      sequenceOf(
        confirmation?.get("confirmationEmailMessageId") as? String,
        confirmation?.get("emailMessageId") as? String,
        application["emailMessageId"] as? String,
      ).filterNotNull().filter(String::isNotBlank).forEach(::add)
      (application["emailMessageIds"] as? List<*>)
        .orEmpty()
        .filterIsInstance<String>()
        .filter(String::isNotBlank)
        .forEach(::add)
    }
    val companyId = application["companyId"] as? String

    return emails.filter { email ->
      if (!isConfirmationEmail(email)) {
        return@filter false
      }
      val emailId = (email["id"] as? String) ?: (email["messageId"] as? String)
      val directlyLinked = emailId != null && emailId in linkedMessageIds
      val linkedToApplication = email["applicationId"] == applicationId
      val linkedToCompany = companyId != null && email["companyId"] == companyId
      directlyLinked || linkedToApplication || linkedToCompany
    }
  }

  private fun isConfirmationEmail(email: Map<String, Any?>): Boolean {
    val status = (email["status"] as? String)?.uppercase(Locale.ROOT)
    if (status in confirmationStatuses) {
      return true
    }
    val content = "${email["subject"]} ${email["snippet"]}".lowercase(Locale.ROOT)
    return confirmationPhrases.any(content::contains)
  }

  private fun receivedAt(email: Map<String, Any?>): Instant? =
    ApplicationEligibilityEvaluator.parseInstant(email["receivedAt"])

  private fun applicationId(application: Map<String, Any?>): String? = sequenceOf("id", "applicationId", "documentId")
    .mapNotNull { application[it] as? String }
    .firstOrNull(String::isNotBlank)

  private fun isWithinWindow(
    submittedAt: Instant,
    receivedAt: Instant,
    window: Duration,
  ): Boolean = Duration.between(submittedAt, receivedAt).abs() <= window
}

/** Aggregated email verification counts and discrepancy IDs produced by [SubmissionEmailValidator.validate]. */
internal data class SubmissionEmailValidationResult(
  /** Number of qualifying submissions matched to a confirmation email within the allowed window. */
  internal val verifiedSubmissionCount: Int,
  /** Application IDs lacking any matching confirmation email. */
  internal val unverifiedSubmissionIds: List<String>,
  /** Application IDs whose confirmation email timestamp fell outside the tolerance window or lacked a submit time. */
  internal val timestampMismatchIds: List<String>,
)
