package dev.fnc314.aijobtracker.records.parser

import kotlinx.serialization.Serializable

/**
 * Shared Firecrawl/Alexandria configuration for provider routing and credit limits.
 *
 * @property teamId Firecrawl team that owns the configured data sources.
 * @property version Version of this repository-managed configuration schema.
 * @property creditBudget Monthly credit limit and warning threshold.
 * @property pipelines Provider routing grouped by workflow stage.
 * @property providers Providers keyed by their stable slug.
 */
@Serializable
public data class FirecrawlDataSourcesConfig(
  /** Firecrawl team that owns the configured data sources. */
  public val teamId: String,
  /** Version of this repository-managed configuration schema. */
  public val version: String,
  /** Monthly credit limit and warning threshold. */
  public val creditBudget: CreditBudget,
  /** Provider routing grouped by workflow stage. */
  public val pipelines: PipelineRouting,
  /** Providers keyed by their stable slug. */
  public val providers: Map<String, ProviderEntry>,
)

/**
 * Monthly Firecrawl credit budget and early-warning threshold.
 *
 * @property monthlyLimit Maximum credits budgeted for a month.
 * @property warnThreshold Fraction of the monthly limit at which to warn.
 */
@Serializable
public data class CreditBudget(
  /** Maximum credits budgeted for a month. */
  public val monthlyLimit: Int,
  /** Fraction of the monthly limit at which to warn. */
  public val warnThreshold: Double,
)

/**
 * Routing configuration for the supported application pipelines.
 *
 * @property scrape Providers used to find and retrieve job postings.
 * @property rank Providers used as ranking signals.
 * @property companyMetadataEnrichment Providers used for company metadata.
 * @property interview Providers used for interview research.
 * @property outreach Providers used for outreach and contact verification.
 * @property utilities General-purpose data providers.
 */
@Serializable
public data class PipelineRouting(
  /** Providers used to find and retrieve job postings. */
  public val scrape: PipelineStage,
  /** Providers used as ranking signals. */
  public val rank: RankStage,
  /** Providers used for company metadata. */
  public val companyMetadataEnrichment: EnrichmentStage,
  /** Providers used for interview research. */
  public val interview: InterviewStage,
  /** Providers used for outreach and contact verification. */
  public val outreach: OutreachStage,
  /** General-purpose data providers. */
  public val utilities: UtilityStage,
)

/**
 * Primary and fallback providers for a pipeline stage.
 *
 * @property primary Providers tried first, in priority order.
 * @property fallback Providers tried if primary providers are unavailable.
 */
@Serializable
public data class PipelineStage(
  /** Providers tried first, in priority order. */
  public val primary: List<String>,
  /** Providers tried if primary providers are unavailable. */
  public val fallback: List<String>,
)

/**
 * Providers that contribute ranking signals.
 *
 * @property signals Providers supplying ranking signals.
 */
@Serializable
public data class RankStage(
  /** Providers supplying ranking signals. */
  public val signals: List<String>,
)

/**
 * Providers used for company metadata enrichment.
 *
 * @property primary Preferred enrichment providers.
 * @property fallback Providers used when primary enrichment is unavailable.
 * @property baseline Sources used as a basic reference layer.
 */
@Serializable
public data class EnrichmentStage(
  /** Preferred enrichment providers. */
  public val primary: List<String>,
  /** Providers used when primary enrichment is unavailable. */
  public val fallback: List<String>,
  /** Sources used as a basic reference layer. */
  public val baseline: List<String>,
)

/**
 * Providers used to research companies and recent news for interviews.
 *
 * @property intel Providers supplying company intelligence.
 * @property newsSearch Providers used to search for recent news.
 */
@Serializable
public data class InterviewStage(
  /** Providers supplying company intelligence. */
  public val intel: List<String>,
  /** Providers used to search for recent news. */
  public val newsSearch: List<String>,
)

/**
 * Providers used for outreach discovery and verification.
 *
 * @property primary Preferred outreach providers.
 * @property fallback Providers used when primary outreach is unavailable.
 * @property verification Providers used to verify contact details.
 */
@Serializable
public data class OutreachStage(
  /** Preferred outreach providers. */
  public val primary: List<String>,
  /** Providers used when primary outreach is unavailable. */
  public val fallback: List<String>,
  /** Providers used to verify contact details. */
  public val verification: List<String>,
)

/**
 * General-purpose providers available to utility workflows.
 *
 * @property general General-purpose providers.
 */
@Serializable
public data class UtilityStage(
  /** General-purpose providers. */
  public val general: List<String>,
)

/**
 * Registry metadata for a provider, keyed by its stable slug in the parent config.
 *
 * @property code Provider code assigned by the data-source catalog.
 * @property enabled Whether the provider is available for routing.
 */
@Serializable
public data class ProviderEntry(
  /** Provider code assigned by the data-source catalog. */
  public val code: String,
  /** Whether the provider is available for routing. */
  public val enabled: Boolean,
)
