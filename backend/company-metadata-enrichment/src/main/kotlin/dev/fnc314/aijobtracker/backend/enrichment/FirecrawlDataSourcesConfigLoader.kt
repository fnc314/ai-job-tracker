package dev.fnc314.aijobtracker.backend.enrichment

import dev.fnc314.aijobtracker.records.parser.FirecrawlDataSourcesConfig
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Reads the shared Firecrawl data-source model from its configured JSON file.
 */
public object FirecrawlDataSourcesConfigLoader {
  private val json: Json = Json { ignoreUnknownKeys = true }

  /**
   * Loads the Firecrawl/Alexandria provider configuration.
   *
   * @param configFile JSON configuration file; defaults to the path in
   *   `FIRECRAWL_DATA_SOURCES_CONFIG` or `.config/firecrawl/providers.json`.
   * @return The decoded shared provider and pipeline configuration.
   * @throws IllegalArgumentException if the configuration file does not exist.
   */
  public fun load(
    configFile: File = File(
      System.getenv("FIRECRAWL_DATA_SOURCES_CONFIG") ?: ".config/firecrawl/providers.json",
    ),
  ): FirecrawlDataSourcesConfig {
    require(configFile.isFile) { "Firecrawl data-source config not found: ${configFile.path}" }
    return json.decodeFromString(configFile.readText())
  }
}
