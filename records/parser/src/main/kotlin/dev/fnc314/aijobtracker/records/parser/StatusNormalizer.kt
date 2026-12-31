package dev.fnc314.aijobtracker.records.parser

/**
 * Normalizes legacy, human-entered, or unstructured status strings into canonical Firestore status keys.
 *
 * Provides status rank ordering for terminal UI list displays and identifies terminal application lifecycle states.
 */
public object StatusNormalizer {
  private val canonicalStatuses: Set<String> =
    setOf(
      UNSPECIFIED_STATUS,
      "NO_RESPONSE",
      "OFFER_DECLINED",
      "APPLICATION_WITHDRAWN",
      "PULLED",
      "REJECTED",
      "DRAFTING",
      "DRAFTED",
      "RANKED",
      "SUBMITTED",
      "RECRUITER_SCREENED",
      "INTERVIEWING",
      "NEGOTIATING_PRE_OFFER",
      "OFFER",
      "NEGOTIATING_POST_OFFER",
      "HIRED",
    )

  private val legacyStatusMap: Map<String, String> =
    mapOf(
      "scraped" to UNSPECIFIED_STATUS,
      "status:scraped" to UNSPECIFIED_STATUS,
      "unspecified" to UNSPECIFIED_STATUS,
      "" to UNSPECIFIED_STATUS,
      "draft" to "DRAFTED",
      "drafting" to "DRAFTING",
      "status:drafting" to "DRAFTING",
      "drafted" to "DRAFTED",
      "ranked" to "RANKED",
      "status:ranked" to "RANKED",
      "lead" to "DRAFTED",
      "status:lead" to "DRAFTED",
      "applied" to "SUBMITTED",
      "status:applied" to "SUBMITTED",
      "submitted" to "SUBMITTED",
      "screening" to "RECRUITER_SCREENED",
      "recruiter_screen" to "RECRUITER_SCREENED",
      "recruiter_screened" to "RECRUITER_SCREENED",
      "recruiter-screen" to "RECRUITER_SCREENED",
      "recruiter-screened" to "RECRUITER_SCREENED",
      "interview" to "INTERVIEWING",
      "interviewing" to "INTERVIEWING",
      "status:interview" to "INTERVIEWING",
      "onsite" to "INTERVIEWING",
      "negotiating_pre_offer" to "NEGOTIATING_PRE_OFFER",
      "negotiating-pre-offer" to "NEGOTIATING_PRE_OFFER",
      "offer" to "OFFER",
      "offer_expected" to "OFFER",
      "status:offer" to "OFFER",
      "negotiating_post_offer" to "NEGOTIATING_POST_OFFER",
      "negotiating-post-offer" to "NEGOTIATING_POST_OFFER",
      "hired" to "HIRED",
      "status:hired" to "HIRED",
      "rejected" to "REJECTED",
      "status:rejected" to "REJECTED",
      "no-response" to "NO_RESPONSE",
      "no_response" to "NO_RESPONSE",
      "no response" to "NO_RESPONSE",
      "status:no-response" to "NO_RESPONSE",
      "offer-declined" to "OFFER_DECLINED",
      "offer_declined" to "OFFER_DECLINED",
      "offer declined" to "OFFER_DECLINED",
      "status:offer-declined" to "OFFER_DECLINED",
      "withdrawn" to "APPLICATION_WITHDRAWN",
      "application_withdrawn" to "APPLICATION_WITHDRAWN",
      "application-withdrawn" to "APPLICATION_WITHDRAWN",
      "status:withdrawn" to "APPLICATION_WITHDRAWN",
      "pulled" to "PULLED",
      "status:pulled" to "PULLED",
    )

  private const val RANK_NO_RESPONSE = 0
  private const val RANK_OFFER_DECLINED = 1
  private const val RANK_WITHDRAWN = 2
  private const val RANK_REJECTED = 3
  private const val RANK_DRAFT = 4
  private const val RANK_SUBMITTED = 5
  private const val RANK_SCREENED = 6
  private const val RANK_INTERVIEWING = 7
  private const val RANK_NEGOTIATING_PRE = 8
  private const val RANK_OFFER = 9
  private const val RANK_NEGOTIATING_POST = 10
  private const val RANK_HIRED = 11

  /**
   * Numerical sort ranking assigned to each canonical status key (ranks 0-11).
   * Terminal inactive states (ranks 0-3), active funnel states (ranks 4-10), terminal success (rank 11).
   */
  public val statusRank: Map<String, Int> =
    mapOf(
      UNSPECIFIED_STATUS to RANK_DRAFT,
      "NO_RESPONSE" to RANK_NO_RESPONSE,
      "OFFER_DECLINED" to RANK_OFFER_DECLINED,
      "APPLICATION_WITHDRAWN" to RANK_WITHDRAWN,
      "PULLED" to RANK_WITHDRAWN,
      "REJECTED" to RANK_REJECTED,
      "DRAFTED" to RANK_DRAFT,
      "DRAFTING" to RANK_DRAFT,
      "RANKED" to RANK_DRAFT,
      "SUBMITTED" to RANK_SUBMITTED,
      "RECRUITER_SCREENED" to RANK_SCREENED,
      "INTERVIEWING" to RANK_INTERVIEWING,
      "NEGOTIATING_PRE_OFFER" to RANK_NEGOTIATING_PRE,
      "OFFER" to RANK_OFFER,
      "NEGOTIATING_POST_OFFER" to RANK_NEGOTIATING_POST,
      "HIRED" to RANK_HIRED,
      // Legacy support
      "LEAD" to RANK_DRAFT,
      "APPLIED" to RANK_SUBMITTED,
      "INTERVIEW" to RANK_INTERVIEWING,
      "OFFER_EXPECTED" to RANK_OFFER,
      "status:no-response" to RANK_NO_RESPONSE,
      "status:offer-declined" to RANK_OFFER_DECLINED,
      "status:withdrawn" to RANK_WITHDRAWN,
      "status:rejected" to RANK_REJECTED,
      "status:lead" to RANK_DRAFT,
      "status:drafting" to RANK_DRAFT,
      "status:applied" to RANK_SUBMITTED,
      "status:interview" to RANK_INTERVIEWING,
      "status:offer" to RANK_OFFER,
      "status:hired" to RANK_HIRED,
    )

  /**
   * The set of canonical terminal statuses where the candidate's application cycle has completed.
   */
  public val terminalStatuses: Set<String> =
    setOf(
      UNSPECIFIED_STATUS,
      "NO_RESPONSE",
      "OFFER_DECLINED",
      "APPLICATION_WITHDRAWN",
      "PULLED",
      "REJECTED",
      "HIRED",
      // Legacy support
      "status:no-response",
      "status:offer-declined",
      "status:withdrawn",
      "status:pulled",
      "status:rejected",
      "status:hired",
    )

  /**
   * Maps an arbitrary raw status string to a valid canonical status identifier.
   *
   * Performs case-insensitive matching and whitespace trimming. Unmapped input falls back to the neutral
   * [UNSPECIFIED_STATUS] (a scraped, not-yet-ranked record) — never to `SUBMITTED`, so an unknown string
   * can never silently advance a record through the funnel.
   *
   * @param raw The raw status text to normalize.
   * @return The canonical status key (e.g., `"INTERVIEWING"`).
   */
  public fun normalizeStatus(raw: String): String {
    val trimmed = raw.trim()
    val upper = trimmed.uppercase()
    if (upper in canonicalStatuses) {
      return upper
    }
    val lower = trimmed.lowercase()
    return legacyStatusMap[lower] ?: UNSPECIFIED_STATUS
  }

  /** Neutral wire status for scraped, not-yet-ranked records (proto `TRACKER_STATUS_UNSPECIFIED`). */
  public const val UNSPECIFIED_STATUS: String = "TRACKER_STATUS_UNSPECIFIED"

  /** Canonical lifecycle states prior to formal submission where generated application documents remain mutable. */
  public val preSubmissionStatuses: Set<String> =
    setOf(
      UNSPECIFIED_STATUS,
      "RANKED",
      "DRAFTING",
      "DRAFTED",
    )

  /**
   * Canonical lifecycle states at or beyond `SUBMITTED` where the HR-visible submission packet
   * (CV, cover letter, application answers, posting) is strictly immutable.
   *
   * `PULLED` is excluded because a posting may be closed before submission occurs.
   */
  public val submissionLockedStatuses: Set<String> =
    setOf(
      "SUBMITTED",
      "RECRUITER_SCREENED",
      "INTERVIEWING",
      "NEGOTIATING_PRE_OFFER",
      "OFFER",
      "NEGOTIATING_POST_OFFER",
      "HIRED",
      "REJECTED",
      "NO_RESPONSE",
      "OFFER_DECLINED",
      "APPLICATION_WITHDRAWN",
    )

  /**
   * Returns `true` when [status] indicates the application has entered `SUBMITTED` or a subsequent
   * post-submission state, locking its HR-visible artifacts against mutation.
   *
   * @param status Raw or canonical application status string.
   * @return `true` if submitted/locked; `false` if null, blank, pre-submission, or `PULLED`.
   */
  public fun isSubmissionLocked(status: String?): Boolean {
    if (status.isNullOrBlank()) {
      return false
    }
    return normalizeStatus(status) in submissionLockedStatuses
  }

  /**
   * Returns `true` when [status] represents a pre-submission state prior to formal filing.
   *
   * @param status Raw or canonical application status string.
   * @return `true` if null, blank, or in [preSubmissionStatuses].
   */
  public fun isPreSubmissionStatus(status: String?): Boolean {
    if (status.isNullOrBlank()) {
      return true
    }
    return normalizeStatus(status) in preSubmissionStatuses
  }

  /**
   * Validates whether transitioning from [fromStatus] to [toStatus] preserves post-submission immutability.
   *
   * An application in a submission-locked state cannot regress back into a pre-submission state
   * (`RANKED`, `DRAFTING`, `DRAFTED`, `TRACKER_STATUS_UNSPECIFIED`).
   *
   * @param fromStatus Current stored status of the application.
   * @param toStatus Proposed target status.
   * @return `true` if the transition is permitted; `false` if it would regress a submitted application.
   */
  public fun canTransitionStatus(fromStatus: String?, toStatus: String): Boolean {
    if (isSubmissionLocked(fromStatus) && isPreSubmissionStatus(toStatus)) {
      return false
    }
    return true
  }

  private const val DEFAULT_STATUS_RANK: Int = 99

  /**
   * Computes derived presentation properties for a given canonical status.
   *
   * @param status The canonical status key.
   * @return A map containing `"statusRank"` ([Int]) and `"isOpen"` ([Boolean]).
   */
  public fun deriveStatusFields(status: String): Map<String, Any> {
    val normalized = normalizeStatus(status)
    return mapOf(
      "statusRank" to (statusRank[normalized] ?: DEFAULT_STATUS_RANK),
      "isOpen" to (normalized !in terminalStatuses),
    )
  }
}
