package dev.fnc314.aijobtracker.backend

import com.google.cloud.firestore.Firestore
import dev.fnc314.aijobtracker.backend.service.CompanyEnrichmentService
import dev.fnc314.aijobtracker.backend.service.CompanyEnrichmentService.CompanyEnrichmentRequest
import dev.fnc314.aijobtracker.backend.service.CompanyMaintenanceService
import dev.fnc314.aijobtracker.backend.service.CompanyMetricsService
import dev.fnc314.aijobtracker.backend.service.EmailDiscoveryService
import dev.fnc314.aijobtracker.backend.service.EmailSyncService
import dev.fnc314.aijobtracker.backend.service.EventTimelineService
import dev.fnc314.aijobtracker.backend.service.LocalScrapeCacheImporter
import dev.fnc314.aijobtracker.backend.service.LocalScrapeImportSummary
import java.io.File

/**
 * Core backend service facade managing server-side transaction workflows, event chaining,
 * metrics aggregation, email classification, and Firestore maintenance routines.
 */
public object BackendService {
  /**
   * Lazily initialized direct remote database client handle.
   */
  public val remoteDatabase: Firestore
    get() = BackendBootstrap.remoteDatabase

  /**
   * Explicitly initializes the underlying Firebase application instance using available credentials.
   */
  public fun initFirebaseApp(): Unit {
    BackendBootstrap.initFirebase()
  }

  /**
   * Appends an event to an application's event subcollection within a transactional boundary.
   *
   * Validates cryptographic hash linkage against the previous event, updates timeline aggregates,
   * updates company metrics, and guarantees idempotent replay handling.
   *
   * @param applicationId Identifier of target job application.
   * @param eventPayload Raw map containing event details and metadata.
   * @param idempotencyKey Optional key for deduplicating repeated webhook or batch submissions.
   * @return Result map describing transaction outcome and created event metadata.
   */
  public fun appendEventTransactional(
    applicationId: String,
    eventPayload: Map<String, Any?>,
    idempotencyKey: String? = null,
  ): Map<String, Any?> = EventTimelineService.appendEventTransactional(applicationId, eventPayload, idempotencyKey)

  /**
   * Identifies and marks stale proposals as expired if older than the retention threshold.
   *
   * @param expirationDays Maximum age in days before a pending proposal is considered expired (default 14).
   * @return Count of expired proposals updated.
   */
  public fun expireStaleProposals(expirationDays: Long = DEFAULT_PROPOSAL_EXPIRATION_DAYS): Int =
    CompanyMetricsService.expireStaleProposals(expirationDays)

  /**
   * Processes pending sync requests that have reached or passed their due timestamp.
   *
   * Transitions matching documents in `sync-requests` collection from PENDING to DONE.
   *
   * @return Count of processed sync requests.
   */
  public fun processDueSyncs(): Int = CompanyMetricsService.processDueSyncs()

  /**
   * Pure function to calculate company metrics from an array of application document maps.
   */
  public fun calculateMetricsForApplications(applications: List<Map<String, Any?>>): Map<String, Any> =
    CompanyMetricsService.calculateMetricsForApplications(applications)

  /**
   * Recalculates metrics for all companies (or a specific [targetCompanyId])
   * and atomically writes them to Firestore `companies/{companyId}.metrics`.
   */
  public fun recalculateCompanyMetrics(targetCompanyId: String? = null): Map<String, Any> =
    CompanyMetricsService.recalculateCompanyMetrics(targetCompanyId)

  /**
   * Executes periodic maintenance routines across the backend database.
   *
   * Sweeps and expires stale proposals, processes due sync requests, and recalculates company metrics.
   *
   * @return Summary map of routine sweep execution statistics.
   */
  public fun performRoutineSweep(): Map<String, Any> = CompanyMetricsService.performRoutineSweep()

  /**
   * Batch-enriches all company records in Firestore using Hunter.io Company Enrichment API.
   * Credit-aware: stops at 45 API calls to stay within the free tier (50 credits/month).
   * Skips companies enriched within 6 months (based on `lastHunterEnrichedAt`).
   * A company is "fully enriched" if it has `sector`, `linkedinUrl`, and `hunterIoId`.
   */
  public fun batchEnrichCompanies(): Map<String, Any> = CompanyEnrichmentService.batchEnrichCompanies()

  /**
   * Creates a new company record from name and optional website.
   * Derives canonical slug from name, resolves careersUrl from website if provided.
   *
   * @param name Display name of the company.
   * @param website Optional company website URL.
   * @return Result map containing status (`EXISTS` or `CREATED`), `companyId`, and `company` fields.
   */
  public fun addCompany(
    name: String,
    website: String? = null,
  ): Map<String, Any?> = CompanyEnrichmentService.addCompany(name, website)

  /**
   * Deduplicates records in the Firestore `companies` collection and aligns `applications.companyId`
   * to canonical slugs.
   *
   * @param dryRun When `true`, computes and returns all planned merges without mutating Firestore.
   * @return Summary map detailing merged groups, updated applications, renamed documents, and deleted duplicate IDs.
   */
  public fun deduplicateCompanies(dryRun: Boolean = false): Map<String, Any> =
    CompanyMaintenanceService.deduplicateCompanies(dryRun)

  /**
   * Ensures a single company record exists and is enriched with Hunter.io metadata.
   * Reuses cached enrichment when `sector`, `linkedinUrl`, and `hunterIoId` were updated within 6 months.
   *
   * @param companyName Target company display name.
   * @param websiteHint Optional domain or homepage URL extracted from a job posting.
   * @param linkedinUrlHint Optional company LinkedIn URL extracted from a job posting.
   * @return Firestore company metadata map after enrichment.
   */
  public fun ensureCompanyEnriched(
    companyName: String,
    websiteHint: String? = null,
    linkedinUrlHint: String? = null,
  ): Map<String, Any?> = CompanyEnrichmentService.ensureCompanyEnriched(companyName, websiteHint, linkedinUrlHint)

  /**
   * Enriches a company record in Firestore with Hunter.io metadata.
   * Non-destructive and idempotent — only writes fields that are missing or null.
   */
  public fun enrichCompany(
    companyId: String,
    companyName: String,
    linkedinUrl: String? = null,
    industry: String? = null,
    logoUrl: String? = null,
    hunterIoId: String? = null,
    description: String? = null,
    foundedYear: Int? = null,
    companyType: String? = null,
    employees: String? = null,
    employeesCount: Int? = null,
    location: String? = null,
    city: String? = null,
    state: String? = null,
    country: String? = null,
    subIndustry: String? = null,
    twitterHandle: String? = null,
    crunchbaseHandle: String? = null,
    tags: List<String>? = null,
    raised: Long? = null,
  ): Map<String, Any?> = CompanyEnrichmentService.enrichCompany(
    CompanyEnrichmentRequest(
      companyId = companyId,
      companyName = companyName,
      linkedinUrl = linkedinUrl,
      industry = industry,
      logoUrl = logoUrl,
      hunterIoId = hunterIoId,
      description = description,
      foundedYear = foundedYear,
      companyType = companyType,
      employees = employees,
      employeesCount = employeesCount,
      location = location,
      city = city,
      state = state,
      country = country,
      subIndustry = subIndustry,
      twitterHandle = twitterHandle,
      crunchbaseHandle = crunchbaseHandle,
      tags = tags,
      raised = raised,
    ),
  )

  /**
   * Aligns an application's parent record with its events subcollection:
   * recalculates derived notesRendered, timeline, counters, and submissionConfirmation,
   * merging updates atomically into Firestore.
   */
  public fun alignApplication(
    applicationId: String,
    dryRun: Boolean = false,
  ): Map<String, Any?> = EventTimelineService.alignApplication(applicationId, dryRun)

  /**
   * Reassigns an email to an application or updates its evidentiary classification status.
   *
   * Ensures transactional consistency by removing the message ID from the former application's
   * emailMessageIds list and adding it to the new application's emailMessageIds list.
   */
  public fun rectifyEmail(
    messageId: String,
    targetApplicationId: String?,
    status: String,
    isNoise: Boolean = false,
    dryRun: Boolean = false,
  ): Map<String, Any?> = EmailSyncService.rectifyEmail(messageId, targetApplicationId, status, isNoise, dryRun)

  /**
   * A candidate discovered application inferred from email evidence.
   *
   * @property company Discovered employer name.
   * @property companyId Canonical normalized company slug identifier.
   * @property role Discovered position title.
   * @property status Inferred application funnel status.
   * @property messageId Unique source email message identifier.
   * @property subject Email subject line.
   * @property sender Email sender address or header.
   * @property receivedAt ISO-8601 timestamp string when email was received.
   * @property confidence Classification confidence level (e.g. HIGH, MEDIUM, LOW).
   * @property relatedMessageIds Thread or conversation message IDs associated with candidate.
   * @property sourceLabel Email provider label or folder tag.
   */
  public data class DiscoveryCandidate(
    /** Discovered employer name. */
    public val company: String,
    /** Canonical normalized company slug identifier. */
    public val companyId: String,
    /** Discovered position title. */
    public val role: String,
    /** Inferred application funnel status. */
    public val status: String,
    /** Unique source email message identifier. */
    public val messageId: String,
    /** Email subject line. */
    public val subject: String,
    /** Email sender address or header. */
    public val sender: String,
    /** ISO-8601 timestamp string when email was received. */
    public val receivedAt: String?,
    /** Classification confidence level (e.g. HIGH, MEDIUM, LOW). */
    public val confidence: String,
    /** Thread or conversation message IDs associated with candidate. */
    public val relatedMessageIds: List<String>,
    /** Email provider label or folder tag. */
    public val sourceLabel: String?,
  )

  /**
   * Scans the emails collection and inbox file for untracked job applications.
   * Returns a list of discovery candidates that can be staged as proposals.
   */
  public fun discoverUntrackedApplications(
    inboxFile: File? = null,
    since: String? = null,
  ): List<DiscoveryCandidate> = EmailDiscoveryService.discoverUntrackedApplications(inboxFile, since)

  /**
   * Stages discovery proposals in the pending-proposals queue.
   */
  public fun stageDiscoveryProposals(
    candidates: List<DiscoveryCandidate>,
    dryRun: Boolean = false,
  ): Map<String, Any> = EmailDiscoveryService.stageDiscoveryProposals(candidates, dryRun)

  /**
   * Ingests and correlates raw messages from generated/email-inbox.json into the top-level emails collection.
   */
  public fun backfillEmails(
    inboxFile: File? = null,
    dryRun: Boolean = false,
  ): Map<String, Any> = EmailSyncService.backfillEmails(inboxFile, dryRun)

  /**
   * Audits the Firestore `companies` collection to identify ALL records with zero applications.
   *
   * @param dryRun When `true`, computes and returns the audit report without mutating Firestore.
   * @return Summary map with breakdowns by category and detailed lists for interactive review.
   */
  public fun auditOrphanCompanies(dryRun: Boolean = true): Map<String, Any> =
    CompanyMaintenanceService.auditOrphanCompanies(dryRun)

  /**
   * Migrates all companies with zero applications out of the `companies` collection.
   *
   * @param dryRun When `true`, computes and returns the migration report without mutating Firestore.
   * @return Summary map with deleted, migrated, and kept counts.
   */
  public fun migrateZeroAppToPotentials(dryRun: Boolean = true): Map<String, Any> =
    CompanyMaintenanceService.migrateZeroAppToPotentials(dryRun)

  /**
   * Imports local `job-scraper/seen_jobs.json` metadata (and optional legacy markdown reports)
   * into Firestore `scrape-sessions` and `scraped-postings`.
   *
   * @param seenJobsFile Path to `job-scraper/seen_jobs.json`.
   * @param generatedDir Directory scanned for legacy markdown reports when [includeLegacyReports] is true.
   * @param dryRun When `true`, computes session and posting counts without writing to Firestore.
   * @param includeLegacyReports When `true`, includes legacy `generated/scrape-*.md` files.
   * @return [LocalScrapeImportSummary] detailing grouped dates, portals, and counts.
   */
  public fun importLocalScrapes(
    seenJobsFile: File = LocalScrapeCacheImporter.resolveDefaultFile("job-scraper/seen_jobs.json"),
    generatedDir: File = LocalScrapeCacheImporter.resolveDefaultFile("generated"),
    dryRun: Boolean = false,
    includeLegacyReports: Boolean = false,
  ): LocalScrapeImportSummary =
    LocalScrapeCacheImporter().importLocal(
      seenJobsFile = seenJobsFile,
      generatedDir = generatedDir,
      dryRun = dryRun,
      includeLegacyReports = includeLegacyReports,
    )

  private const val DEFAULT_PROPOSAL_EXPIRATION_DAYS: Long = 14L
}
