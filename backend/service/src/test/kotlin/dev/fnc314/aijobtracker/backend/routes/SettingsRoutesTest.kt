package dev.fnc314.aijobtracker.backend.routes

import dev.fnc314.aijobtracker.backend.service.ScoringConfigRepository
import dev.fnc314.aijobtracker.backend.service.ScoringConfigStore
import dev.fnc314.aijobtracker.records.parser.SchemaVersion
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SettingsRoutesTest {
  private val jsonCodec = Json { ignoreUnknownKeys = true }

  private class InMemoryScoringConfigStore : ScoringConfigStore {
    var doc: Map<String, Any?>? = null

    override fun readDocument(): Map<String, Any?>? = doc

    override fun writeDocument(fields: Map<String, Any?>) {
      doc = fields
    }
  }

  @Test
  fun `GET settings scoring-weights returns bucketed defaults at schemaVersion 15`(): Unit =
    testApplication {
      val repo = ScoringConfigRepository(InMemoryScoringConfigStore())
      application {
        routing {
          settingsRoutes(repo)
        }
      }

      val response = client.get("/settings/scoring-weights")
      assertEquals(HttpStatusCode.OK, response.status)
      val body = jsonCodec.parseToJsonElement(response.bodyAsText()).jsonObject
      assertEquals(SchemaVersion.CURRENT, body["schemaVersion"]?.jsonPrimitive?.int)
      assertEquals("DEFAULT", body["source"]?.jsonPrimitive?.content)

      val weights = body["weights"]?.jsonObject ?: error("Missing weights object")
      assertTrue("dimensions" in weights)
      assertTrue("multipliers" in weights)
      val location = weights["location"]?.jsonObject ?: error("Missing location bucket")
      assertEquals(15, location["maxPenalty"]?.jsonPrimitive?.int)
      assertEquals(false, location["override"]?.jsonPrimitive?.boolean)
    }

  @Test
  fun `PUT settings scoring-weights persists bucketed destination edits and round-trips via GET`(): Unit =
    testApplication {
      val repo = ScoringConfigRepository(InMemoryScoringConfigStore())
      application {
        routing {
          settingsRoutes(repo)
          rankingRoutes(repo)
        }
      }

      val putResp =
        client.put("/settings/scoring-weights") {
          contentType(ContentType.Application.Json)
          setBody(sampleScoringWeightsPayload())
        }
      assertEquals(HttpStatusCode.OK, putResp.status)
      val savedJson = jsonCodec.parseToJsonElement(putResp.bodyAsText()).jsonObject
      assertEquals("FIRESTORE", savedJson["source"]?.jsonPrimitive?.content)

      val getResp = client.get("/settings/scoring-weights")
      assertEquals(HttpStatusCode.OK, getResp.status)
      val fetched = jsonCodec.parseToJsonElement(getResp.bodyAsText()).jsonObject
      assertLocationOverridesPersisted(fetched)

      val rankResp =
        client.post("/jobs/rank") {
          contentType(ContentType.Application.Json)
          setBody(
            """{"text": "Staff Android Engineer\nCompany: Acme\nLocation: Denver, CO\nKotlin Jetpack Compose"}""",
          )
        }
      assertEquals(HttpStatusCode.OK, rankResp.status)
      val rankJson = jsonCodec.parseToJsonElement(rankResp.bodyAsText()).jsonObject
      assertEquals("PASS", rankJson["locationVerdict"]?.jsonPrimitive?.content)
      assertEquals(
        8,
        rankJson["location"]
          ?.jsonObject
          ?.get("points")
          ?.jsonPrimitive
          ?.int,
      )
    }

  private fun sampleScoringWeightsPayload(): String =
    """
    {
      "weights": {
        "dimensions": { "technical": 0.40, "experience": 0.25, "behavioral": 0.15, "career": 0.20 },
        "multipliers": { "roleLevel": 1.0, "sector": 1.0, "location": 1.0 },
        "location": {
          "override": false,
          "maxPenalty": 10,
          "tiers": {
            "tier1": ["remote", "pittsburgh", "denver"],
            "tier2": ["new york", "san francisco"],
            "tier3": ["boston"]
          },
          "regions": {
            "progressiveIslands": ["austin", "raleigh"],
            "moderateConservativeStates": ["NC", "OH"],
            "strongConservativeStates": ["TX"]
          }
        }
      }
    }
    """.trimIndent()

  private fun assertLocationOverridesPersisted(fetched: kotlinx.serialization.json.JsonObject) {
    val location =
      fetched["weights"]?.jsonObject?.get("location")?.jsonObject
        ?: error("Missing location bucket")
    assertEquals(10, location["maxPenalty"]?.jsonPrimitive?.int)
    val tier1 =
      location["tiers"]
        ?.jsonObject
        ?.get("tier1")
        ?.jsonArray
        ?.map { it.jsonPrimitive.content }
        ?: error("Missing tiers.tier1")
    assertTrue("denver" in tier1)
  }

  @Test
  fun `PUT settings scoring-weights returns 400 on invalid sum or penalty cap`(): Unit =
    testApplication {
      val repo = ScoringConfigRepository(InMemoryScoringConfigStore())
      application {
        routing {
          settingsRoutes(repo)
        }
      }

      val badSumResp =
        client.put("/settings/scoring-weights") {
          contentType(ContentType.Application.Json)
          setBody("""{"dimensions":{"technical":0.8,"experience":0.8,"behavioral":0.1,"career":0.1}}""")
        }
      assertEquals(HttpStatusCode.BadRequest, badSumResp.status)

      val badPenaltyResp =
        client.put("/settings/scoring-weights") {
          contentType(ContentType.Application.Json)
          setBody("""{"location":{"maxPenalty":25}}""")
        }
      assertEquals(HttpStatusCode.BadRequest, badPenaltyResp.status)
    }
}
