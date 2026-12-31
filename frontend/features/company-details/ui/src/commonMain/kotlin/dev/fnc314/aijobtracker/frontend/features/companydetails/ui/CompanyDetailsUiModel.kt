package dev.fnc314.aijobtracker.frontend.features.companydetails.ui

import androidx.compose.runtime.Immutable
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.widgets.JobApplicationCardUiModel
import kotlin.time.Instant

/** Presentation model summarizing company profile metadata, metrics, and applications. */
@Immutable
internal data class CompanyDetailsUiModel(
  /** Canonical company document identifier. */
  internal val companyId: String,
  /** Display name of the company. */
  internal val companyName: String,
  /** Optional company website URL. */
  internal val website: String? = null,
  /** Optional industry or sector label. */
  internal val industry: String? = null,
  /** Optional company logo image URL. */
  internal val logoUrl: String? = null,
  /** Optional fallback PNG logo URL when [logoUrl] fails to load. */
  internal val logoFallbackUrl: String? = null,
  /** Optional company LinkedIn profile URL. */
  internal val linkedinUrl: String? = null,
  /** Single-character fallback monogram derived from [companyName]. */
  internal val companyInitial: String =
    companyName.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?",
  /** Mean fit score across applications for this company. */
  internal val averageFitScore: Double = 0.0,
  /** Formatted display text for [averageFitScore]. */
  internal val averageFitScoreText: String = if (averageFitScore > 0.0) {
    "${averageFitScore.toInt()}"
  } else {
    "—"
  },
  /** Formatted salary range summary across roles at this company. */
  internal val salaryRangeDisplay: String = "",
  /** Display name of the primary application channel used for this company. */
  internal val primaryChannelDisplay: String = "",
  /** Comma-separated summary of locations associated with this company. */
  internal val locationsText: String = "",
  /** Count of applications currently in draft stage. */
  internal val draftCount: Int = 0,
  /** Percentage of applications in draft stage. */
  internal val draftPercentage: Float = 0f,
  /** Count of submitted applications. */
  internal val submittedCount: Int = 0,
  /** Percentage of submitted applications. */
  internal val submittedPercentage: Float = 0f,
  /** Count of applications in active interviewing stages. */
  internal val interviewingCount: Int = 0,
  /** Percentage of applications in active interviewing stages. */
  internal val interviewingPercentage: Float = 0f,
  /** Count of applications that reached an offer. */
  internal val offerCount: Int = 0,
  /** Percentage of applications that reached an offer. */
  internal val offerPercentage: Float = 0f,
  /** Count of rejected applications. */
  internal val rejectedCount: Int = 0,
  /** Percentage of rejected applications. */
  internal val rejectedPercentage: Float = 0f,
  /** Application card models associated with this company. */
  internal val applications: List<JobApplicationCardUiModel> = emptyList(),
)

/** Maps a domain [company] and its [applications] into a [CompanyDetailsUiModel]. */
internal fun toCompanyDetailsUiModel(company: Company, applications: List<JobApplication>): CompanyDetailsUiModel {
  val m = company.metrics
  val counts = m?.counts
  val percentages = m?.percentages
  val applicationCardUiModels = applications.map { app -> app.toCardUiModel(company.logoUrl) }

  return CompanyDetailsUiModel(
    companyId = company.id,
    companyName = company.name,
    website = company.website,
    industry = company.industry,
    logoUrl = company.logoUrl,
    logoFallbackUrl = company.logoFallbackUrl,
    linkedinUrl = company.linkedinUrl,
    averageFitScore = m?.averageFitScore ?: 0.0,
    salaryRangeDisplay = m?.salaryRange?.display.orEmpty(),
    primaryChannelDisplay = m?.primaryChannel?.displayName().orEmpty(),
    locationsText = m?.locations?.joinToString(", ").orEmpty(),
    draftCount = counts?.draft ?: 0,
    draftPercentage = percentages?.draft ?: 0f,
    submittedCount = counts?.submitted ?: 0,
    submittedPercentage = percentages?.submitted ?: 0f,
    interviewingCount = counts?.interview ?: 0,
    interviewingPercentage = percentages?.interview ?: 0f,
    offerCount = counts?.offer ?: 0,
    offerPercentage = percentages?.offer ?: 0f,
    rejectedCount = counts?.rejected ?: 0,
    rejectedPercentage = percentages?.rejected ?: 0f,
    applications = applicationCardUiModels,
  )
}

private fun JobApplication.toCardUiModel(logoUrl: String?): JobApplicationCardUiModel = JobApplicationCardUiModel(
  id = id,
  companyName = company,
  roleTitle = role ?: "Role Unavailable",
  locationText = location,
  status = status,
  statusDisplayName = status.displayName,
  fitScore = fitRating,
  fitScoreText = fitRating?.let { "Fit $it" },
  createdAt = createdAt,
  updatedAt = updatedAt,
  firstActivityAt = timeline?.firstActivityAt ?: Instant.DISTANT_PAST,
  logoUrl = logoUrl,
)
