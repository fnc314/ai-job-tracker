package dev.fnc314.aijobtracker.backend.scraping

import dev.fnc314.aijobtracker.backend.scraping.model.ScrapedJobPosting
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException

/**
 * Native Kotlin HTTP scraper for company career boards hosted on SmartRecruiters ATS.
 */
public class SmartRecruitersPortalScraper(
    private val client: HttpClient = HttpClient(CIO),
    private val targetCompanies: List<String> = listOf("Square", "smartrecruiters", "visa", "BoschGroup", "Skechers")
) : PortalScraper {

    override fun invoke(query: String, location: String): Flow<ScrapedJobPosting> = flow {
        val queryLower = query.lowercase().trim()
        val locationLower = location.lowercase().trim()

        for (company in targetCompanies) {
            val postings = fetchCompanyPostings(company, query, queryLower, locationLower)
            for (posting in postings) {
                emit(posting)
            }
        }
    }

    private suspend fun fetchCompanyPostings(
        company: String,
        query: String,
        queryLower: String,
        locationLower: String
    ): List<ScrapedJobPosting> {
        return try {
            val queryParam = if (query.isNotBlank()) "&q=${query.trim()}" else ""
            val url = "https://api.smartrecruiters.com/v1/companies/$company/postings?limit=50$queryParam"
            val responseBody = client.get(url).bodyAsText()
            val rootObj = Json.parseToJsonElement(responseBody).jsonObject
            val contentArray = rootObj["content"]?.jsonArray ?: return emptyList()
            contentArray.mapNotNull { element ->
                toPostingOrNull(element.jsonObject, company, queryLower, locationLower)
            }
        } catch (e: IOException) {
            System.err.println("SmartRecruiters scraper network error for '$company': ${e.message}")
            emptyList()
        } catch (e: SerializationException) {
            System.err.println("SmartRecruiters scraper JSON parse error for '$company': ${e.message}")
            emptyList()
        } catch (e: IllegalArgumentException) {
            System.err.println("SmartRecruiters scraper payload error for '$company': ${e.message}")
            emptyList()
        } catch (e: ResponseException) {
            System.err.println("SmartRecruiters scraper HTTP error for '$company': ${e.message}")
            emptyList()
        }
    }

    private fun toPostingOrNull(
        obj: JsonObject,
        company: String,
        queryLower: String,
        locationLower: String
    ): ScrapedJobPosting? {
        val title = obj.stringField("name")
        if (title.isBlank()) return null

        val locObj = obj["location"]?.jsonObject
        val fullLocation = locObj?.stringField("fullLocation").orEmpty()
            .ifBlank { locObj?.stringField("city").orEmpty() }
        val isRemote = locObj?.get("remote")?.jsonPrimitive?.booleanOrNull ?: false
        val loc = formatLocation(fullLocation, isRemote)

        val matchesQuery = queryLower.isEmpty() || title.lowercase().contains(queryLower)
        val matchesLocation = locationLower.isEmpty() ||
            loc.lowercase().contains(locationLower) ||
            (locationLower.contains("remote") && isRemote)

        if (!matchesQuery || !matchesLocation) return null

        val id = obj.stringField("id")
        val jobUrl = "https://jobs.smartrecruiters.com/$company/$id"
        return ScrapedJobPosting(
            id = id.ifBlank { jobUrl.hashCode().toString() },
            portal = "SMARTRECRUITERS",
            title = title,
            company = company,
            location = loc,
            url = jobUrl,
            description = ""
        )
    }

    private fun formatLocation(fullLocation: String, isRemote: Boolean): String =
        if (isRemote && !fullLocation.contains("Remote", ignoreCase = true)) {
            "$fullLocation (Remote)"
        } else {
            fullLocation.ifBlank { "Unspecified" }
        }

    private fun JsonObject.stringField(key: String): String =
        this[key]?.jsonPrimitive?.content.orEmpty()
}
