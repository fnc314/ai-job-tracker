package dev.fnc314.aijobtracker.backend.routes

import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

public class BrowserExtensionRoutesTest {
  private val json = Json { ignoreUnknownKeys = true }

  @Test
  public fun `ExtensionAutofillMapper maps standard semantic fields and flags custom prompts`() {
    val profile = ExtensionCandidateProfile(
      firstName = "Jane",
      lastName = "Doe",
      email = "jane@example.com",
      phone = "555-010-0000",
      linkedInUrl = "https://linkedin.com/in/janedoe",
      githubUrl = "https://github.com/janedoe",
    )
    val fields = listOf(
      ExtensionFormField(
        fieldId = "first_name",
        name = "first_name",
        label = "First Name",
        autocomplete = "given-name",
      ),
      ExtensionFormField(fieldId = "email", name = "email", label = "Email", type = "email"),
      ExtensionFormField(fieldId = "linkedin", label = "LinkedIn Profile"),
      ExtensionFormField(fieldId = "resume", label = "Resume/CV", type = "file"),
      ExtensionFormField(fieldId = "custom_q1", label = "Why do you want to work at Acme?", type = "textarea"),
    )

    val result = ExtensionAutofillMapper.mapFields("app-123", fields, profile)

    assertEquals(3, result.populatedCount)
    assertEquals(1, result.reviewCount)
    assertEquals("Jane", result.entries[0].value)
    assertEquals("jane@example.com", result.entries[1].value)
    assertEquals("https://linkedin.com/in/janedoe", result.entries[2].value)
    assertFalse(result.entries[3].needsReview)
    assertTrue(result.entries[4].needsReview)
  }

  @Test
  public fun `GET by-url returns 400 when url parameter is missing`() = testApplication {
    application {
      routing {
        browserExtensionRoutes()
      }
    }

    val response = client.get("/api/applications/by-url")
    assertEquals(HttpStatusCode.BadRequest, response.status)
  }

  @Test
  public fun `POST autofill map returns mapped entries over HTTP`() = testApplication {
    application {
      routing {
        browserExtensionRoutes()
      }
    }

    val request = ExtensionAutofillRequest(
      applicationId = "app-456",
      fields = listOf(
        ExtensionFormField(fieldId = "email", label = "Email Address", type = "email"),
      ),
      profile = ExtensionCandidateProfile(email = "jane@example.com"),
    )

    val response = client.post("/api/autofill/map") {
      contentType(ContentType.Application.Json)
      setBody(json.encodeToString(request))
    }

    assertEquals(HttpStatusCode.OK, response.status)
    val body = json.decodeFromString<ExtensionAutofillResponse>(response.bodyAsText())
    assertEquals(1, body.populatedCount)
    assertEquals("jane@example.com", body.entries.first().value)
  }
}
