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
 * Native Kotlin HTTP scraper querying Algolia API for comments in monthly Hacker News "Who is hiring?" threads.
 */
public class HackerNewsPortalScraper(
    private val client: HttpClient = HttpClient(CIO)
) : PortalScraper {

    private companion object {
        private const val HEADER_FALLBACK_LENGTH: Int = 80
        private val HTML_TAG_REGEX = Regex("<[^>]+>")
    }

    override fun invoke(query: String, location: String): Flow<ScrapedJobPosting> = flow {
        val queryParam = query.ifBlank { "Android" }.trim()
        val locationLower = location.lowercase().trim()
        val postings = fetchHiringPostings(queryParam, locationLower)
        for (posting in postings) {
            emit(posting)
        }
    }

    private suspend fun fetchHiringPostings(
        queryParam: String,
        locationLower: String
    ): List<ScrapedJobPosting> {
        return try {
            val storyId = fetchLatestStoryId() ?: return emptyList()
            val commentsBody = client.get(
                "https://hn.algolia.com/api/v1/search?tags=comment,story_$storyId&query=$queryParam&hitsPerPage=50"
            ).bodyAsText()
            val commentHits = Json.parseToJsonElement(commentsBody).jsonObject["hits"]?.jsonArray ?: return emptyList()
            commentHits.mapNotNull { element ->
                toPostingOrNull(element.jsonObject, queryParam, locationLower)
            }
        } catch (e: IOException) {
            System.err.println("HackerNews scraper network error: ${e.message}")
            emptyList()
        } catch (e: SerializationException) {
            System.err.println("HackerNews scraper JSON parse error: ${e.message}")
            emptyList()
        } catch (e: IllegalArgumentException) {
            System.err.println("HackerNews scraper payload error: ${e.message}")
            emptyList()
        } catch (e: ResponseException) {
            System.err.println("HackerNews scraper HTTP error: ${e.message}")
            emptyList()
        }
    }

    private suspend fun fetchLatestStoryId(): String? {
        val storyBody = client.get(
            "https://hn.algolia.com/api/v1/search_by_date?tags=story,author_whoishiring&hitsPerPage=10"
        ).bodyAsText()
        val storyHits = Json.parseToJsonElement(storyBody).jsonObject["hits"]?.jsonArray ?: return null
        val hiringStory = storyHits.firstOrNull { hit ->
            val title = hit.jsonObject["title"]?.jsonPrimitive?.content?.lowercase().orEmpty()
            title.contains("who is hiring") && !title.contains("wants to be hired")
        }?.jsonObject ?: return null
        return hiringStory["objectID"]?.jsonPrimitive?.content
    }

    private fun toPostingOrNull(
        hit: JsonObject,
        queryParam: String,
        locationLower: String
    ): ScrapedJobPosting? {
        val objectId = hit.stringField("objectID")
        val author = hit.stringField("author")
        val cleanText = hit.stringField("comment_text")
            .replace(HTML_TAG_REGEX, " ")
            .replace("&amp;", "&")
            .replace("&#x2F;", "/")
            .replace("&quot;", "\"")
        val lines = cleanText.split("\n").map { it.trim() }.filter { it.isNotBlank() }
        val header = lines.firstOrNull() ?: cleanText.take(HEADER_FALLBACK_LENGTH)
        val parts = header.split("|").map { it.trim() }

        val company = parts.firstOrNull().orEmpty().ifBlank { author }
        val role = parts.getOrNull(1).orEmpty().ifBlank { queryParam }
        val loc = parts.getOrNull(2) ?: "Remote"
        val matchesLocation = locationLower.isEmpty() ||
            loc.lowercase().contains(locationLower) ||
            cleanText.lowercase().contains(locationLower)

        if (!matchesLocation) return null

        return ScrapedJobPosting(
            id = objectId,
            portal = "HACKER_NEWS",
            title = role,
            company = company,
            location = loc,
            url = "https://news.ycombinator.com/item?id=$objectId",
            description = cleanText
        )
    }

    private fun JsonObject.stringField(key: String): String =
        this[key]?.jsonPrimitive?.content.orEmpty()
}
