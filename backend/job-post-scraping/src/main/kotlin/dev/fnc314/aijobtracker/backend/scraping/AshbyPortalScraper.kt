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
 * Native Kotlin HTTP scraper for company career boards hosted on Ashby ATS.
 */
public class AshbyPortalScraper(
    private val client: HttpClient = HttpClient(CIO),
    private val targetBoards: List<String> = listOf("openai", "ramp", "linear", "retool", "vercel", "cursor", "perplexity", "anthropic")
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
            val url = "https://api.ashbyhq.com/posting-api/job-board/$board"
            val responseBody = client.get(url).bodyAsText()
            parseAshbyResponse(board, responseBody, queryLower, locationLower)
        } catch (e: IOException) {
            System.err.println("Ashby scraper network error for board '$board': ${e.message}")
            emptyList()
        } catch (e: SerializationException) {
            System.err.println("Ashby scraper JSON parse error for board '$board': ${e.message}")
            emptyList()
        } catch (e: IllegalArgumentException) {
            System.err.println("Ashby scraper payload error for board '$board': ${e.message}")
            emptyList()
        } catch (e: ResponseException) {
            System.err.println("Ashby scraper HTTP error for board '$board': ${e.message}")
            emptyList()
        }
    }

    private fun parseAshbyResponse(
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

        val isRemote = obj["isRemote"]?.jsonPrimitive?.booleanOrNull ?: false
        val loc = obj["location"]?.jsonPrimitive?.content ?: if (isRemote) "Remote" else "Unspecified"
        val matchesQuery = queryLower.isEmpty() || title.lowercase().contains(queryLower)
        val matchesLocation = locationLower.isEmpty() ||
            loc.lowercase().contains(locationLower) ||
            (locationLower.contains("remote") && isRemote)

        if (!matchesQuery || !matchesLocation) return null

        val id = obj.stringField("id")
        val jobUrl = obj.stringField("jobUrl")
        return ScrapedJobPosting(
            id = id.ifBlank { jobUrl.hashCode().toString() },
            portal = "ASHBY",
            title = title,
            company = board.replaceFirstChar { it.uppercase() },
            location = loc,
            url = jobUrl,
            description = obj.stringField("descriptionPlain")
        )
    }

    private fun JsonObject.stringField(key: String): String =
        this[key]?.jsonPrimitive?.content.orEmpty()
}
