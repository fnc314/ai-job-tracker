package dev.fnc314.aijobtracker.frontend.features.companieslist.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.data.factory.Factory
import dev.fnc314.aijobtracker.frontend.core.data.model.ApplicationPolicy
import dev.fnc314.aijobtracker.frontend.core.data.model.Company
import dev.fnc314.aijobtracker.frontend.core.data.model.CompanyMetrics
import dev.fnc314.aijobtracker.frontend.core.data.model.LogoFormat
import dev.fnc314.aijobtracker.frontend.core.data.model.LogoShape
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteRecord
import dev.fnc314.aijobtracker.frontend.core.data.util.InstantParser
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.features.companieslist.data.source.RemoteCompaniesListDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val STOP_WORDS = setOf("the", "a", "an", "of", "and")
private val CORP_SUFFIXES = setOf("inc", "llc", "corp", "corporation", "ltd", "co", "company")
private val SLUG_STRIP_REGEX = Regex("[^a-z0-9]+")
private val PARENTHETICAL_REGEX = Regex("(?<=\\w)\\s*\\([A-Za-z0-9]+\\)")

private val COMPANY_SLUG_ALIASES: Map<String, String> = mapOf(
  "meta-platforms" to "meta",
  "facebook" to "meta",
  "motorola" to "motorola-solutions",
  "motorola-mobility" to "motorola-solutions",
  "ford-motor-company" to "ford-motor",
  "ford" to "ford-motor",
  "alphabet" to "google",
  "square" to "block",
  "pnc-financial-services" to "pnc",
  "pnc-bank" to "pnc",
  "jpmorgan" to "jpmorgan-chase",
  "jp-morgan" to "jpmorgan-chase",
  "jp-morgan-chase" to "jpmorgan-chase",
)

internal fun canonicalCompanySlug(raw: String): String {
  if (raw.isBlank()) return ""
  val stripped = raw.trim().replace(PARENTHETICAL_REGEX, "")
  val rawSlug = SLUG_STRIP_REGEX.replace(stripped.lowercase(), "-").trim('-')
  if (rawSlug.isEmpty()) return ""
  val tokens = rawSlug.split("-").filter { it.isNotEmpty() }
  val filtered = tokens.filter { it !in STOP_WORDS && it !in CORP_SUFFIXES }
  val finalTokens = filtered.ifEmpty { tokens }
  val deduped = mutableListOf<String>()
  for (token in finalTokens) {
    if (deduped.lastOrNull() != token) {
      deduped.add(token)
    }
  }
  val candidate = deduped.joinToString("-")
  return COMPANY_SLUG_ALIASES[candidate] ?: candidate
}

internal class RemoteCompaniesListDataSourceImpl(private val remoteDataSource: RemoteDataSource) :
  RemoteCompaniesListDataSource {

  override suspend operator fun invoke(): List<Company> = withContext(Dispatchers.Default) {
    AppLogger.d(TAG) { "Fetching companies collection" }
    val mapped = remoteDataSource
      .getCollection("companies")
      .map(::mapRecordToCompany)
    deduplicateCompanies(mapped).also {
      AppLogger.d(TAG) { "Fetched companies raw=${mapped.size} deduped=${it.size}" }
    }
  }

  private companion object {
    const val TAG = "RemoteCompaniesListDS"
  }

  private fun deduplicateCompanies(companies: List<Company>): List<Company> = companies
    .groupBy { company ->
      canonicalCompanySlug(company.name)
        .ifEmpty { canonicalCompanySlug(company.id) }
        .ifEmpty { company.id }
    }
    .map { (canonicalKey, group) ->
      if (group.size == 1) {
        group.first()
      } else {
        mergeCompanyGroup(canonicalKey, group)
      }
    }

  private fun mergeCompanyGroup(canonicalKey: String, group: List<Company>): Company {
    val primary = selectPrimaryCompany(canonicalKey, group)
    val mergedAliases = collectMergedAliases(primary, group)
    val bestMetrics = group
      .mapNotNull { it.metrics }
      .maxByOrNull { it.counts.total }
      ?: primary.metrics
    val bestLogoItem = group.firstOrNull { !it.logoUrl.isNullOrBlank() } ?: primary

    return primary.copy(
      aliases = mergedAliases,
      website = firstNonNullCompanyValue(primary.website, group) { it.website },
      industry = firstNonNullCompanyValue(primary.industry, group) { it.industry },
      logoUrl = bestLogoItem.logoUrl,
      logoFormat = bestLogoItem.logoFormat,
      logoWidth = bestLogoItem.logoWidth,
      logoHeight = bestLogoItem.logoHeight,
      logoShape = bestLogoItem.logoShape,
      logoFetchedAt = bestLogoItem.logoFetchedAt,
      metrics = bestMetrics,
      linkedinUrl = firstNonNullCompanyValue(primary.linkedinUrl, group) { it.linkedinUrl },
      hunterIoId = firstNonNullCompanyValue(primary.hunterIoId, group) { it.hunterIoId },
      description = firstNonNullCompanyValue(primary.description, group) { it.description },
      foundedYear = firstNonNullCompanyValue(primary.foundedYear, group) { it.foundedYear },
      companyType = firstNonNullCompanyValue(primary.companyType, group) { it.companyType },
      employees = firstNonNullCompanyValue(primary.employees, group) { it.employees },
      employeesCount = firstNonNullCompanyValue(primary.employeesCount, group) { it.employeesCount },
      location = firstNonNullCompanyValue(primary.location, group) { it.location },
      city = firstNonNullCompanyValue(primary.city, group) { it.city },
      state = firstNonNullCompanyValue(primary.state, group) { it.state },
      country = firstNonNullCompanyValue(primary.country, group) { it.country },
      subIndustry = firstNonNullCompanyValue(primary.subIndustry, group) { it.subIndustry },
      twitterUrl = firstNonNullCompanyValue(primary.twitterUrl, group) { it.twitterUrl },
      crunchbaseUrl = firstNonNullCompanyValue(primary.crunchbaseUrl, group) { it.crunchbaseUrl },
      lastHunterEnrichedAt =
      firstNonNullCompanyValue(primary.lastHunterEnrichedAt, group) { it.lastHunterEnrichedAt },
      applicationPolicy =
      firstNonNullCompanyValue(primary.applicationPolicy, group) { it.applicationPolicy },
    )
  }

  private fun selectPrimaryCompany(canonicalKey: String, group: List<Company>): Company = group.maxWithOrNull(
    compareBy<Company> { it.id == canonicalKey }
      .thenBy { it.metrics?.counts?.total ?: 0 }
      .thenBy { !it.logoUrl.isNullOrBlank() }
      .thenBy { !it.website.isNullOrBlank() },
  ) ?: group.first()

  private fun collectMergedAliases(primary: Company, group: List<Company>): List<String> {
    val mergedAliases = linkedSetOf<String>()
    for (item in group) {
      mergedAliases.addAll(item.aliases)
      if (item.name != primary.name) mergedAliases.add(item.name)
      if (item.id != primary.id) mergedAliases.add(item.id)
    }
    return mergedAliases.toList()
  }

  private fun <T> firstNonNullCompanyValue(
    primaryValue: T?,
    group: List<Company>,
    valueSelector: (Company) -> T?,
  ): T? = primaryValue ?: group.firstNotNullOfOrNull(valueSelector)

  private data class ParsedCompanyLogo(
    val url: String?,
    val format: LogoFormat,
    val width: Int,
    val height: Int,
    val shape: LogoShape,
    val fetchedAt: kotlin.time.Instant,
  )

  private fun parseCompanyAliases(record: RemoteRecord): List<String> = (record.fields["aliases"] as? List<*>)
    ?.mapNotNull { it?.toString()?.trim() }
    ?.filter { it.isNotEmpty() }
    ?: emptyList()

  private fun parseCompanyLogo(record: RemoteRecord): ParsedCompanyLogo {
    val logoMap = record.fields["logo"] as? Map<*, *>
    val logoUrl = (logoMap?.get("url") as? String) ?: record.getString("logoUrl")
    val logoFormatStr = (
      (logoMap?.get("format") as? String)
        ?: record.getString("logoFormat")
        ?: record.getString("logo_format")
      ).orEmpty().uppercase()
    val logoShapeStr = (
      (logoMap?.get("shape") as? String)
        ?: record.getString("logoShape")
        ?: record.getString("logo_shape")
      ).orEmpty().uppercase()

    return ParsedCompanyLogo(
      url = logoUrl,
      format = runCatching { LogoFormat.valueOf(logoFormatStr) }.getOrDefault(LogoFormat.UNKNOWN),
      width = (
        (logoMap?.get("width") as? Number)?.toInt()
          ?: (record.getLong("logoWidth") ?: record.getLong("logo_width"))?.toInt()
        ) ?: 0,
      height = (
        (logoMap?.get("height") as? Number)?.toInt()
          ?: (record.getLong("logoHeight") ?: record.getLong("logo_height"))?.toInt()
        ) ?: 0,
      shape = runCatching { LogoShape.valueOf(logoShapeStr) }.getOrDefault(LogoShape.UNKNOWN),
      fetchedAt = InstantParser.parse(logoMap?.get("fetchedAt") ?: record.fields["logoFetchedAt"]),
    )
  }

  private fun mapRecordToCompany(record: RemoteRecord): Company {
    val aliases = parseCompanyAliases(record)
    val logo = parseCompanyLogo(record)
    val metrics = CompanyMetrics.fromMap(record.fields["metrics"] as? Map<*, *>)
    val applicationPolicy = ApplicationPolicy.fromMap(record.fields["applicationPolicy"] as? Map<*, *>)

    return Factory.createCompany(
      id = record.id,
      name = record.nonBlankString("name")
        ?: record.nonBlankString("company")
        ?: record.id,
      aliases = aliases,
      website = record.getString("website"),
      industry = record.getString("sector") ?: record.getString("industry"),
      createdAt = InstantParser.parse(
        record.fields["createdAt"] ?: record.fields["created_at"],
      ),
      updatedAt = InstantParser.parse(
        record.fields["updatedAt"] ?: record.fields["updated_at"],
      ),
      logoUrl = logo.url,
      logoFormat = logo.format,
      logoWidth = logo.width,
      logoHeight = logo.height,
      logoShape = logo.shape,
      logoFetchedAt = logo.fetchedAt,
      metrics = metrics,
      linkedinUrl = record.getString("linkedinUrl"),
      hunterIoId = record.getString("hunterIoId"),
      description = record.getString("description"),
      foundedYear = (record.getLong("foundedYear") ?: record.getLong("founded_year"))?.toInt(),
      companyType = record.getString("companyType"),
      employees = record.getString("employees"),
      employeesCount = (record.getLong("employeesCount") ?: record.getLong("employees_count"))?.toInt(),
      location = record.getString("location"),
      city = record.getString("city"),
      state = record.getString("state"),
      country = record.getString("country"),
      subIndustry = record.getString("subIndustry"),
      twitterUrl = record.getString("twitterUrl"),
      crunchbaseUrl = record.getString("crunchbaseUrl"),
      lastHunterEnrichedAt = InstantParser.parse(record.fields["lastHunterEnrichedAt"]),
    ).copy(applicationPolicy = applicationPolicy)
  }

  private fun RemoteRecord.nonBlankString(key: String): String? = getString(key)?.trim()?.takeIf { it.isNotEmpty() }
}
