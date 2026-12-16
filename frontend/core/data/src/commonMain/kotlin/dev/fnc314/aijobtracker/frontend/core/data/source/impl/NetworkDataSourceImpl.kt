package dev.fnc314.aijobtracker.frontend.core.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.data.source.NetworkDataSource
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.io.IOException

/** Default Ktor-backed [NetworkDataSource] implementation for HTTP GET and JSON POST requests. */
internal class NetworkDataSourceImpl(override val client: HttpClient) : NetworkDataSource {
  private companion object {
    private const val SUCCESS_STATUS_RANGE_START: Int = 200
    private const val SUCCESS_STATUS_RANGE_END: Int = 299
  }

  override suspend fun get(url: String, headers: Map<String, String>): String {
    val response = client.get(url) {
      headers.forEach { (name, value) -> header(name, value) }
    }
    ensureSuccess(response.status.value)
    return response.bodyAsText()
  }

  override suspend fun getBytes(url: String, headers: Map<String, String>): ByteArray {
    val response = client.get(url) {
      headers.forEach { (name, value) -> header(name, value) }
    }
    ensureSuccess(response.status.value)
    return response.body()
  }

  override suspend fun postJson(
    url: String,
    jsonBody: String,
    headers: Map<String, String>,
  ): String = client.post(url) {
    contentType(ContentType.Application.Json)
    setBody(jsonBody)
    headers.forEach { (k, v) -> header(k, v) }
  }.bodyAsText()

  private fun ensureSuccess(statusCode: Int) {
    if (statusCode !in SUCCESS_STATUS_RANGE_START..SUCCESS_STATUS_RANGE_END) {
      throw IOException("Unexpected HTTP status $statusCode")
    }
  }
}
