package dev.fnc314.aijobtracker.frontend.core.data.database

import dev.fnc314.aijobtracker.frontend.core.data.database.dao.JobApplicationDao

/**
 * Thread-safe DI container holding a nullable [AppDatabase] instance.
 *
 * Allows non-nullable dependency injection resolution in Koin while safely accommodating
 * platforms or test environments where local database initialization may be skipped or deferred.
 *
 * @property database The underlying [AppDatabase] instance, or null if database storage is unavailable.
 */
public class DatabaseHolder(public val database: AppDatabase?) {
  private var inspectorAttached: Boolean = false

  /**
   * Exposes the [JobApplicationDao] if the database is initialized, or null otherwise.
   */
  public val dao: JobApplicationDao?
    get() = database?.jobApplicationDao()

  /**
   * Synchronizes Room 3 attachment with the KMP Inspector enabled state.
   *
   * Attaches the live database at most once when [enabled] is `true`, preventing duplicate
   * `Inspector.onOpen` listeners. `kmp-inspector-room3` does not provide a detach API; when
   * [enabled] is `false`, `Inspector.enabled` guards publication of database snapshots.
   *
   * @param enabled Whether the KMP Inspector is currently enabled.
   */
  public fun syncInspectorAttachment(enabled: Boolean) {
    val db = database ?: return
    if (!enabled || inspectorAttached) {
      return
    }
    if (attachInspector(db)) {
      inspectorAttached = true
    }
  }
}
