package dev.fnc314.aijobtracker.frontend.features.scraperesult.domain.model

/**
 * Full fixture-backed posting detail used by the investigation destination.
 *
 * @property postingId Stable posting identifier.
 * @property role Posting title.
 * @property employer Employer display name.
 * @property location Human-readable location and work arrangement.
 * @property fitScore Candidate-to-role fit score from 0 to 100.
 * @property source Source portal name.
 * @property url Canonical URL for the original posting.
 * @property recruiters Public recruiter profile links.
 * @property teamPeers Public team profile links.
 * @property fitAssessment Summary of the candidate-to-role fit.
 * @property matchingSkills Skills found in both the role and candidate profile.
 * @property description Plain-text job description.
 */
public data class ScrapePostingDetail(
  public val postingId: String,
  public val role: String,
  public val employer: String,
  public val location: String,
  public val fitScore: Int,
  public val source: String,
  public val url: String,
  public val recruiters: List<ScrapePostingLink>,
  public val teamPeers: List<ScrapePostingLink>,
  public val fitAssessment: String,
  public val matchingSkills: List<String>,
  public val description: String,
)

/**
 * A label and URL for a public posting-related profile or resource.
 *
 * @property label Human-readable name shown in the investigation screen.
 * @property url Address opened when the link is activated.
 */
public data class ScrapePostingLink(
  public val label: String,
  public val url: String,
)
