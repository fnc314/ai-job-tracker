package dev.fnc314.aijobtracker.backend.scraping

import dev.fnc314.aijobtracker.backend.scraping.model.ScrapedJobPosting
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException

/**
 * Native Kotlin HTTP scraper for RemoteOK remote tech postings.
 */
public class RemoteOkPortalScraper(
    private val client: HttpClient = HttpClient(CIO)
) : PortalScraper {

    override fun invoke(query: String, location: String): Flow<ScrapedJobPosting> = flow {
        val queryLower = query.lowercase().trim()
        val locationLower = location.lowercase().trim()
        val postings = fetchRemoteOkPostings(queryLower, locationLower)
        for (posting in postings) {
            emit(posting)
        }
    }

    private suspend fun fetchRemoteOkPostings(
        queryLower: String,
        locationLower: String
    ): List<ScrapedJobPosting> {
        return try {
            val responseBody = client.get("https://remoteok.com/api") {
                header("User-Agent", "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36")
            }.bodyAsText()
            val rawArray = Json.parseToJsonElement(responseBody).jsonArray
            // First item in RemoteOK is a disclaimer object
            val jobsArray = if (rawArray.size > 1) rawArray.drop(1) else emptyList()
            jobsArray.mapNotNull { element ->
                toPostingOrNull(element.jsonObject, queryLower, locationLower)
            }
        } catch (e: IOException) {
            System.err.println("RemoteOK scraper network error: ${e.message}")
            emptyList()
        } catch (e: SerializationException) {
            System.err.println("RemoteOK scraper JSON parse error: ${e.message}")
            emptyList()
        } catch (e: IllegalArgumentException) {
            System.err.println("RemoteOK scraper payload error: ${e.message}")
            emptyList()
        } catch (e: ResponseException) {
            System.err.println("RemoteOK scraper HTTP error: ${e.message}")
            emptyList()
        }
    }

    private fun toPostingOrNull(
        obj: JsonObject,
        queryLower: String,
        locationLower: String
    ): ScrapedJobPosting? {
        val title = obj.stringField("position")
        if (title.isBlank()) return null

        val tags = obj["tags"]?.jsonArray?.mapNotNull { it.jsonPrimitive.content } ?: emptyList()
        val tagsStr = tags.joinToString(" ").lowercase()
        val loc = obj.stringField("location").ifBlank { "Remote" }
        val matchesQuery = queryLower.isEmpty() ||
            title.lowercase().contains(queryLower) ||
            tagsStr.contains(queryLower)
        val matchesLocation = locationLower.isEmpty() ||
            loc.lowercase().contains(locationLower) ||
            locationLower.contains("remote")

        if (!matchesQuery || !matchesLocation) return null

        val id = obj.stringField("id").ifBlank { obj.stringField("slug") }
        val url = obj.stringField("url").ifBlank { "https://remoteok.com/l/$id" }
        return ScrapedJobPosting(
            id = id.ifBlank { url.hashCode().toString() },
            portal = "REMOTEOK",
            title = title,
            company = obj.stringField("company"),
            location = loc,
            url = url,
            description = obj.stringField("description")
        )
    }

    private fun JsonObject.stringField(key: String): String =
        this[key]?.jsonPrimitive?.content.orEmpty()
}
