package dev.fnc314.aijobtracker.frontend.features.documentsviewer.domain.repository

/**
 * Repository contract for fetching text and binary artifact content from remote URLs.
 */
public interface DocumentsViewerRepository {
  /**
   * Fetches text content from the given URL.
   *
   * @param url The URL to fetch.
   * @return The text content or null if the fetch failed.
   */
  public suspend fun fetchText(url: String): String?

  /**
   * Fetches binary content from the given URL without decoding it as text.
   *
   * @param url The URL to fetch.
   * @return The response bytes or null if the fetch failed.
   */
  public suspend fun fetchBytes(url: String): ByteArray?
}
