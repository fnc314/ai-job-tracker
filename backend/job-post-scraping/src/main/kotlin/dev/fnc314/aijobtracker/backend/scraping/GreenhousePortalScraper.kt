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
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException

/**
 * Native Kotlin HTTP scraper for company career boards hosted on Greenhouse ATS.
 */
public class GreenhousePortalScraper(
    private val client: HttpClient = HttpClient(CIO),
    private val targetBoards: List<String> = listOf("duolingo", "figma", "reddit", "gusto", "robinhood", "datadog", "stripe", "pinterest")
) : PortalScraper {

    override fun invoke(query: String, location: String): Flow<ScrapedJobPosting> = flow {
        val queryLower = query.lowercase().trim()
        val locationLower = location.lowercase().trim()

        for (board in targetBoards) {
            val postings = fetchBoardPostings(board, queryLower, locationLower)
            for (posting in postings) {
                emit(posting)
            }
        }
    }

    private suspend fun fetchBoardPostings(
        board: String,
        queryLower: String,
        locationLower: String
    ): List<ScrapedJobPosting> {
        return try {
            val responseBody = client.get("https://boards-api.greenhouse.io/v1/boards/$board/jobs").bodyAsText()
            parseGreenhouseResponse(board, responseBody, queryLower, locationLower)
        } catch (e: IOException) {
            System.err.println("Greenhouse scraper network error for board '$board': ${e.message}")
            emptyList()
        } catch (e: SerializationException) {
            System.err.println("Greenhouse scraper JSON parse error for board '$board': ${e.message}")
            emptyList()
        } catch (e: IllegalArgumentException) {
            System.err.println("Greenhouse scraper payload error for board '$board': ${e.message}")
            emptyList()
        } catch (e: ResponseException) {
            System.err.println("Greenhouse scraper HTTP error for board '$board': ${e.message}")
            emptyList()
        }
    }

    private fun parseGreenhouseResponse(
        board: String,
        responseBody: String,
        queryLower: String,
        locationLower: String
    ): List<ScrapedJobPosting> {
        val rootObj = Json.parseToJsonElement(responseBody).jsonObject
        val jobsArray = rootObj["jobs"]?.jsonArray ?: return emptyList()
        return jobsArray.mapNotNull { element ->
            toPostingOrNull(element.jsonObject, board, queryLower, locationLower)
        }
    }

    private fun toPostingOrNull(
        obj: JsonObject,
        board: String,
        queryLower: String,
        locationLower: String
    ): ScrapedJobPosting? {
        val title = obj.stringField("title")
        if (title.isBlank()) return null

        val loc = obj["location"]?.jsonObject?.get("name")?.jsonPrimitive?.content.orEmpty()
        val matchesQuery = queryLower.isEmpty() ||
            title.lowercase().contains(queryLower) ||
            loc.lowercase().contains(queryLower)
        val matchesLocation = locationLower.isEmpty() || loc.lowercase().contains(locationLower)

        if (!matchesQuery || !matchesLocation) return null

        val id = obj.stringField("id")
        val url = obj.stringField("absolute_url")
        val company = obj.stringField("company_name").ifBlank {
            board.replaceFirstChar { it.uppercase() }
        }
        return ScrapedJobPosting(
            id = id.ifBlank { url.hashCode().toString() },
            portal = "Greenhouse ($board)",
            title = title,
            company = company,
            location = loc.ifBlank { "Unspecified / Remote" },
            url = url,
            description = ""
        )
    }

    private fun JsonObject.stringField(key: String): String =
        this[key]?.jsonPrimitive?.content.orEmpty()
}
