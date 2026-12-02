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
 * Native Kotlin HTTP scraper for company career boards hosted on Lever ATS.
 */
public class LeverPortalScraper(
    private val client: HttpClient = HttpClient(CIO),
    private val targetBoards: List<String> = listOf("spotify", "palantir", "affirm", "twitch", "plaid", "benchling", "eventbrite")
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
            val responseBody = client.get("https://api.lever.co/v0/postings/$board?mode=json").bodyAsText()
            val postingsArray = Json.parseToJsonElement(responseBody).jsonArray
            postingsArray.mapNotNull { element ->
                toPostingOrNull(element.jsonObject, board, queryLower, locationLower)
            }
        } catch (e: IOException) {
            System.err.println("Lever scraper network error for board '$board': ${e.message}")
            emptyList()
        } catch (e: SerializationException) {
            System.err.println("Lever scraper JSON parse error for board '$board': ${e.message}")
            emptyList()
        } catch (e: IllegalArgumentException) {
            System.err.println("Lever scraper payload error for board '$board': ${e.message}")
            emptyList()
        } catch (e: ResponseException) {
            System.err.println("Lever scraper HTTP error for board '$board': ${e.message}")
            emptyList()
        }
    }

    private fun toPostingOrNull(
        obj: JsonObject,
        board: String,
        queryLower: String,
        locationLower: String
    ): ScrapedJobPosting? {
        val title = obj.stringField("text")
        if (title.isBlank()) return null

        val categories = obj["categories"]?.jsonObject
        val loc = categories?.stringField("location")?.ifBlank { null }
            ?: obj.stringField("workplaceType").ifBlank { "Unspecified / Remote" }
        val matchesQuery = queryLower.isEmpty() ||
            title.lowercase().contains(queryLower) ||
            loc.lowercase().contains(queryLower)
        val matchesLocation = locationLower.isEmpty() || loc.lowercase().contains(locationLower)

        if (!matchesQuery || !matchesLocation) return null

        val id = obj.stringField("id")
        val url = obj.stringField("hostedUrl")
        return ScrapedJobPosting(
            id = id.ifBlank { url.hashCode().toString() },
            portal = "Lever ($board)",
            title = title,
            company = board.replaceFirstChar { it.uppercase() },
            location = loc,
            url = url,
            description = ""
        )
    }

    private fun JsonObject.stringField(key: String): String =
        this[key]?.jsonPrimitive?.content.orEmpty()
}
