package dev.fnc314.aijobtracker.records.parser

/**
 * Canonical tracker schema version shared across persistence, backend services, and clients.
 */
public object SchemaVersion {
  /** Current schema version matching `tracker.schema.json`. */
  public const val CURRENT: Int = 15
}
