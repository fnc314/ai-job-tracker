package dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.client

import dev.fnc314.tools.jobtracker.internal.terminal.gradlebuildviewer.model.WorkspaceBuildReport
import kotlinx.serialization.json.Json
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * Loads [WorkspaceBuildReport] payloads from either a local loopback HTTP server
 * (`--url`) or a local JSON file (`--file`).
 */
public class BuildReportClient(
  private val json: Json =
    Json {
      ignoreUnknownKeys = true
      isLenient = true
    },
  private val httpClient: HttpClient =
    HttpClient
      .newBuilder()
      .connectTimeout(Duration.ofSeconds(HTTP_TIMEOUT_SECONDS))
      .build(),
) {
  /**
   * Fetches and deserializes a [WorkspaceBuildReport] from [url].
   *
   * @param url HTTP endpoint serving `workspace-report.json`.
   * @return Parsed [WorkspaceBuildReport].
   */
  public fun fetchFromUrl(url: String): WorkspaceBuildReport {
    val request =
      HttpRequest
        .newBuilder()
        .uri(URI.create(url))
        .timeout(Duration.ofSeconds(HTTP_TIMEOUT_SECONDS))
        .GET()
        .build()
    val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())
    check(response.statusCode() in HTTP_OK_RANGE) {
      "Failed to fetch build report from $url (HTTP ${response.statusCode()})"
    }
    return json.decodeFromString(WorkspaceBuildReport.serializer(), response.body())
  }

  /**
   * Reads and deserializes a [WorkspaceBuildReport] from a local [file].
   *
   * @param file Path to `workspace-report.json`.
   * @return Parsed [WorkspaceBuildReport].
   */
  public fun loadFromFile(file: File): WorkspaceBuildReport {
    require(file.isFile) { "Build report file not found: ${file.absolutePath}" }
    return json.decodeFromString(WorkspaceBuildReport.serializer(), file.readText())
  }

  private companion object {
    private const val HTTP_TIMEOUT_SECONDS: Long = 10L
    private val HTTP_OK_RANGE: IntRange = 200..299
  }
}
