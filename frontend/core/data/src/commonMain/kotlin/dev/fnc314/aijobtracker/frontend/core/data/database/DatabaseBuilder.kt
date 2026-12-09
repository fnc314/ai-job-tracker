package dev.fnc314.aijobtracker.frontend.core.data.database

import androidx.room3.RoomDatabase
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger

/** Canonical SQLite database filename shared across Room 3 builders and KMP Inspector. */
internal const val DATABASE_FILE_NAME: String = "ai_job_tracker.db"

/**
 * Platform-specific factory function resolving the [RoomDatabase.Builder] for [AppDatabase].
 *
 * Implemented across Android (with Context file paths), Desktop JVM (user home directory),
 * iOS (sandbox document directory), and Web (Wasm/JS memory or worker drivers).
 *
 * @return The preconfigured [RoomDatabase.Builder] or null if the platform environment does not support SQLite.
 */
public expect fun getDatabaseBuilder(): RoomDatabase.Builder<AppDatabase>?

/**
 * Attaches the Room 3 database to the platform-specific KMP Inspector database panel when supported.
 * Returns whether the attachment was performed; unsupported platforms return `false`.
 *
 * @param database Database to expose in the Inspector.
 * @return `true` if the database was attached, or `false` if attachment was skipped or unsupported.
 */
public expect fun attachInspector(database: AppDatabase): Boolean

/**
 * Safe initializer building and opening the [AppDatabase] instance.
 *
 * Logs initialization errors (such as missing native driver symbols or unsupported web workers)
 * and returns null without crashing the application host.
 *
 * @return The operational [AppDatabase] instance, or null if initialization fails.
 */
public fun createLocalDatabase(): AppDatabase? = runCatching {
  getDatabaseBuilder()
    ?.fallbackToDestructiveMigration(dropAllTables = true)
    ?.build()
}.onFailure { error ->
  AppLogger.e("DatabaseBuilder", error) { "Failed to create local Room database" }
}.getOrNull()
