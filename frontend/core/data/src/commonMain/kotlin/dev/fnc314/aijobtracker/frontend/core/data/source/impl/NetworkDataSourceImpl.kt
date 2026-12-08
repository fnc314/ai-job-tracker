package dev.fnc314.aijobtracker.frontend.core.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.data.source.NetworkDataSource
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType

internal class NetworkDataSourceImpl(override val client: HttpClient) : NetworkDataSource {
  override suspend fun get(url: String): String = client.get(url).bodyAsText()

  override suspend fun postJson(
    url: String,
    jsonBody: String,
    headers: Map<String, String>,
  ): String = client.post(url) {
    contentType(ContentType.Application.Json)
    setBody(jsonBody)
    headers.forEach { (k, v) -> header(k, v) }
  }.bodyAsText()
}
