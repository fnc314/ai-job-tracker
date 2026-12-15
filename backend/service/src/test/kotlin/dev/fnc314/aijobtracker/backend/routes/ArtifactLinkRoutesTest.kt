package dev.fnc314.aijobtracker.backend.routes

import dev.fnc314.aijobtracker.backend.security.ApiKeyAuthPlugin
import dev.fnc314.aijobtracker.backend.security.ApiKeyAuthSettings
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.install
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class ArtifactLinkRoutesTest {

  @Test
  fun `given an existing artifact when requesting content then return the stored bytes`() = testApplication {
    val expectedBytes = "%PDF test bytes".encodeToByteArray()
    var requestedObject: Pair<String, String>? = null
    application {
      routing {
        artifactRoutes { bucketName, blobPath ->
          requestedObject = bucketName to blobPath
          expectedBytes
        }
      }
    }

    val response = client.get(
      "/artifacts/content?url=gs%3A%2F%2Fassets-bucket%2Fartifacts%2Fapp%2Fcv.pdf",
    )

    assertEquals(HttpStatusCode.OK, response.status)
    assertContentEquals(expectedBytes, response.body<ByteArray>())
    assertEquals("assets-bucket" to "artifacts/app/cv.pdf", requestedObject)
  }

  @Test
  fun `given an authorized request when creating an artifact link then return a scoped signed path`() =
    testApplication {
      val previousKeyProvider = ApiKeyAuthSettings.keyProvider
      ApiKeyAuthSettings.keyProvider = { "test-secret" }
      try {
        application {
          routing {
            route("") {
              install(ApiKeyAuthPlugin)
              artifactRoutes()
            }
          }
        }

        val response = client.get("/artifacts/link?url=gs%3A%2F%2Fassets-bucket%2Fartifacts%2Fapp%2Fcv.pdf") {
          header("X-Api-Key", "test-secret")
        }
        assertEquals(HttpStatusCode.OK, response.status)
        val signedPath = response.bodyAsText()
        assertTrue(
          signedPath.startsWith("/artifacts/content?url=gs%3A%2F%2Fassets-bucket%2Fartifacts%2Fapp%2Fcv.pdf&expires="),
        )
        assertTrue(signedPath.contains("&signature="))

        val rejectedResponse = client.get(
          "/artifacts/content?url=gs%3A%2F%2Fassets-bucket%2Fartifacts%2Fapp%2Fcv.pdf&expires=1000&signature=invalid",
        )
        assertEquals(HttpStatusCode.Forbidden, rejectedResponse.status)
      } finally {
        ApiKeyAuthSettings.keyProvider = previousKeyProvider
      }
    }
}
