package dev.fnc314.aijobtracker.frontend.features.companydetails.data.repository.impl

import dev.fnc314.aijobtracker.frontend.core.data.factory.Factory
import dev.fnc314.aijobtracker.frontend.core.data.model.ApplicationChannel
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.data.model.CompanyMetrics
import dev.fnc314.aijobtracker.frontend.core.data.model.CompanyWithApplications
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.LogoFormat
import dev.fnc314.aijobtracker.frontend.core.data.model.LogoShape
import dev.fnc314.aijobtracker.frontend.core.data.model.Timeline
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteRecord
import dev.fnc314.aijobtracker.frontend.core.data.util.InstantParser
import dev.fnc314.aijobtracker.frontend.features.companydetails.domain.repository.CompanyDetailsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.time.Instant

/** Creates a [CompanyDetailsRepository] backed by [remoteDataSource]. */
public fun createCompanyDetailsRepository(remoteDataSource: RemoteDataSource): CompanyDetailsRepository =
  CompanyDetailsRepositoryImpl(remoteDataSource)

/** Default [CompanyDetailsRepository] implementation loading a company and its applications remotely. */
internal class CompanyDetailsRepositoryImpl(private val remoteDataSource: RemoteDataSource) :
  CompanyDetailsRepository {

  override suspend fun invoke(companyId: String): CompanyWithApplications? {
    return withContext(Dispatchers.Default) {
      val companyRecord = remoteDataSource.getDocument("companies", companyId) ?: return@withContext null
      val company = mapRecordToCompany(companyRecord)

      val allApplications = remoteDataSource.getCollection("applications").map(::mapRecordToJobApplication)
      val matchedApplications = allApplications.filter { app ->
        val companyName = company.name.lowercase().trim()
        val companyIdLower = company.id.lowercase().trim()
        val appCompany = app.company.lowercase().trim()
        appCompany == companyName ||
          appCompany == companyIdLower ||
          company.aliases.any { it.lowercase().trim() == appCompany } ||
          app.id.startsWith("$companyIdLower-")
      }

      CompanyWithApplications(
        company = company,
        applications = matchedApplications,
      )
    }
  }

  private fun mapRecordToCompany(record: RemoteRecord): Company {
    val logo = parseLogoMetadata(record)
    val metrics = CompanyMetrics.fromMap(record.fields["metrics"] as? Map<*, *>)

    return Factory.createCompany(
      id = record.id,
      name = record.nonBlankString("name")
        ?: record.nonBlankString("company")
        ?: record.id,
      aliases = parseAliases(record),
      website = record.getString("website"),
      industry = record.getString("sector") ?: record.getString("industry"),
      createdAt = parseRecordInstant(record, "createdAt", "created_at"),
      updatedAt = parseRecordInstant(record, "updatedAt", "updated_at"),
      logoUrl = logo.url,
      logoFallbackUrl = record.getString("logoFallbackUrl"),
      logoFormat = logo.format,
      logoWidth = logo.width,
      logoHeight = logo.height,
      logoShape = logo.shape,
      logoFetchedAt = logo.fetchedAt ?: Instant.DISTANT_PAST,
      metrics = metrics,
      linkedinUrl = record.getString("linkedinUrl"),
    )
  }

  private fun parseAliases(record: RemoteRecord): List<String> {
    val rawAliases = record.fields["aliases"] as? List<*> ?: return emptyList()
    return rawAliases
      .mapNotNull { it?.toString()?.trim() }
      .filter { it.isNotEmpty() }
  }

  private fun parseLogoMetadata(record: RemoteRecord): LogoMetadata {
    val logoMap = record.fields["logo"] as? Map<*, *>
    val formatName = firstString(record, logoMap, "format", "logoFormat", "logo_format").orEmpty().uppercase()
    val shapeName = firstString(record, logoMap, "shape", "logoShape", "logo_shape").orEmpty().uppercase()
    return LogoMetadata(
      url = firstString(record, logoMap, "url", "logoUrl"),
      format = runCatching { LogoFormat.valueOf(formatName) }.getOrDefault(LogoFormat.UNKNOWN),
      width = firstInt(record, logoMap, "width", "logoWidth", "logo_width"),
      height = firstInt(record, logoMap, "height", "logoHeight", "logo_height"),
      shape = runCatching { LogoShape.valueOf(shapeName) }.getOrDefault(LogoShape.UNKNOWN),
      fetchedAt = InstantParser.parse(logoMap?.get("fetchedAt") ?: record.fields["logoFetchedAt"]),
    )
  }

  private fun firstString(
    record: RemoteRecord,
    nestedMap: Map<*, *>?,
    nestedKey: String,
    vararg recordKeys: String,
  ): String? {
    val fromMap = nestedMap?.get(nestedKey) as? String
    if (fromMap != null) {
      return fromMap
    }
    return recordKeys.firstNotNullOfOrNull { record.getString(it) }
  }

  private fun firstInt(
    record: RemoteRecord,
    nestedMap: Map<*, *>?,
    nestedKey: String,
    vararg recordKeys: String,
  ): Int {
    val fromMap = (nestedMap?.get(nestedKey) as? Number)?.toInt()
    if (fromMap != null) {
      return fromMap
    }
    return recordKeys.firstNotNullOfOrNull { record.getLong(it)?.toInt() } ?: 0
  }

  private fun parseRecordInstant(
    record: RemoteRecord,
    primaryKey: String,
    fallbackKey: String,
  ): Instant = InstantParser.parse(record.fields[primaryKey] ?: record.fields[fallbackKey])

  /** Parsed company logo metadata extracted from a remote company record. */
  private data class LogoMetadata(
    /** Resolved logo image URL, if present. */
    internal val url: String?,
    /** Parsed logo file format. */
    internal val format: LogoFormat,
    /** Logo width in pixels. */
    internal val width: Int,
    /** Logo height in pixels. */
    internal val height: Int,
    /** Parsed logo aspect shape. */
    internal val shape: LogoShape,
    /** Timestamp when the logo was fetched, or `null` if unknown. */
    internal val fetchedAt: Instant?,
  )

  private fun mapRecordToJobApplication(record: RemoteRecord): JobApplication {
    val timeline = parseTimeline(record.fields["timeline"] as? Map<*, *>)
    val createdAt = InstantParser.parse(record.fields["createdAt"] ?: record.fields["created_at"])
    val updatedAt = InstantParser.parse(record.fields["updatedAt"] ?: record.fields["updated_at"])
    val submittedAt = resolveSubmittedAt(record)
    val submissionConfirmedAt = resolveSubmissionConfirmedAt(record)

    return Factory.createJobApplication(
      id = record.id,
      company = record.nonBlankString("company") ?: record.nonBlankString("name") ?: "Unknown Company",
      role = record.nonBlankString("role") ?: record.nonBlankString("title"),
      location = record.nonBlankString("location"),
      status = TrackerStatus.fromRemote(record.getString("status")),
      channel = ApplicationChannel.fromRemote(record.getString("channel")),
      jobId = record.getString("jobId"),
      jobUrl = record.getString("jobUrl"),
      description = record.getString("description"),
      fitRating = (record.getLong("fitScore") ?: record.getLong("fitRating"))?.toInt(),
      timeline = timeline,
      notesRendered = record.getString("notesRendered"),
      createdAt = createdAt,
      updatedAt = updatedAt,
      submittedAt = submittedAt,
      submissionConfirmedAt = submissionConfirmedAt,
    )
  }

  private fun parseTimeline(map: Map<*, *>?): Timeline? {
    if (map == null) {
      return null
    }
    return Timeline(
      firstActivityAt = InstantParser.parse(map["firstActivityAt"] ?: map["first_activity_at"]),
      lastActivityAt = InstantParser.parse(map["lastActivityAt"] ?: map["last_activity_at"]),
      daysSinceActivity = ((map["daysSinceActivity"] ?: map["days_since_activity"]) as? Number)?.toInt() ?: 0,
      nextFollowUpAt = InstantParser.parse(map["nextFollowUpAt"] ?: map["next_follow_up_at"]),
    )
  }

  private fun resolveSubmittedAt(record: RemoteRecord): Instant? {
    val submittedAt = record.getInstant("submittedAt")
    if (submittedAt != Instant.DISTANT_PAST) {
      return submittedAt
    }
    val legacyDate = record.getInstant("date")
    return if (legacyDate != Instant.DISTANT_PAST) {
      legacyDate
    } else {
      null
    }
  }

  private fun resolveSubmissionConfirmedAt(record: RemoteRecord): Instant? {
    val confirmedAt = record.getInstant("submissionConfirmedAt")
    return if (confirmedAt != Instant.DISTANT_PAST) {
      confirmedAt
    } else {
      null
    }
  }

  private fun RemoteRecord.nonBlankString(key: String): String? = getString(key)?.trim()?.takeIf { it.isNotEmpty() }
}
