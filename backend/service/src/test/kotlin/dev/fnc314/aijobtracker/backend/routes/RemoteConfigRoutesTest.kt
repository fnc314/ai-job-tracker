package dev.fnc314.aijobtracker.backend.routes

import dev.fnc314.aijobtracker.backend.service.RemoteConfigService
import dev.fnc314.aijobtracker.backend.service.RemoteConfigTemplateSource
import dev.fnc314.aijobtracker.backend.service.ScoringConfigRepository
import dev.fnc314.aijobtracker.backend.service.ScoringConfigStore
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class RemoteConfigRoutesTest {
  private val jsonCodec = Json { ignoreUnknownKeys = true }

  private class FakeTemplateSource(private val params: Map<String, String>?) : RemoteConfigTemplateSource {
    override operator fun invoke(): Map<String, String>? = params
  }

  private class InMemoryStore : ScoringConfigStore {
    var doc: Map<String, Any?>? = null
    override fun readDocument(): Map<String, Any?>? = doc
    override fun writeDocument(fields: Map<String, Any?>) {
      doc = fields
    }
    override fun deleteDocument() {
      doc = null
    }
  }

  @Test
  fun `GET config remote returns RemoteConfigSnapshot from source`(): Unit = testApplication {
    val service = RemoteConfigService(
      source = FakeTemplateSource(
        mapOf(
          RemoteConfigService.KEY_NAV_BACK_STACK_BEHAVIOR to "ADD",
          RemoteConfigService.KEY_THEME_SEED_COLOR_HEX to "#123456",
          RemoteConfigService.KEY_APP_ICON_VARIANT to "RED_ON_BLACK",
        ),
      ),
    )
    application {
      routing {
        remoteConfigRoutes(service)
      }
    }

    val response = client.get("/config/remote")
    assertEquals(HttpStatusCode.OK, response.status)
    val body = jsonCodec.parseToJsonElement(response.bodyAsText()).jsonObject
    assertEquals("ADD", body["navBackStackBehavior"]?.jsonPrimitive?.content)
    assertEquals("#123456", body["themeSeedColorHex"]?.jsonPrimitive?.content)
    assertEquals("RED_ON_BLACK", body["appIconVariant"]?.jsonPrimitive?.content)
    assertEquals("REMOTE_CONFIG", body["source"]?.jsonPrimitive?.content)
  }

  @Test
  fun `ScoringConfigRepository resolves FIRESTORE over REMOTE_CONFIG and resets cleanly`(): Unit = testApplication {
    val weightsJson =
      """{"dimensions":{"technical":0.4,"experience":0.2,"behavioral":0.2,"career":0.2}}"""
    val remoteService = RemoteConfigService(
      source = FakeTemplateSource(
        mapOf(RemoteConfigService.KEY_SCRAPE_SCORING_WEIGHTS to weightsJson),
      ),
    )
    val store = InMemoryStore()
    val repo = ScoringConfigRepository(store = store, remoteConfigService = remoteService)

    // Without Firestore override, falls back to REMOTE_CONFIG
    val fromRemote = repo.getScoringConfig()
    assertEquals("REMOTE_CONFIG", fromRemote.source)
    assertEquals(0.4, fromRemote.weights.dimensions.technical)

    // With Firestore override, FIRESTORE wins
    store.writeDocument(
      mapOf(
        "weights" to mapOf(
          "dimensions" to mapOf("technical" to 0.5, "experience" to 0.2, "behavioral" to 0.15, "career" to 0.15),
        ),
      ),
    )
    val fromFirestore = repo.getScoringConfig()
    assertEquals("FIRESTORE", fromFirestore.source)
    assertEquals(0.5, fromFirestore.weights.dimensions.technical)

    // DELETE /settings/scoring-weights clears override and restores REMOTE_CONFIG
    application {
      routing {
        settingsRoutes(repo)
      }
    }
    val deleteResponse = client.delete("/settings/scoring-weights")
    assertEquals(HttpStatusCode.OK, deleteResponse.status)
    val resetBody = jsonCodec.parseToJsonElement(deleteResponse.bodyAsText()).jsonObject
    assertEquals("REMOTE_CONFIG", resetBody["source"]?.jsonPrimitive?.content)
    val dimensions = resetBody["weights"]?.jsonObject?.get("dimensions")?.jsonObject
    val technical = dimensions?.get("technical")?.jsonPrimitive?.double
    assertEquals(0.4, technical)
  }
}
