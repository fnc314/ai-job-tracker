package dev.fnc314.aijobtracker.frontend.core.data.database

import androidx.room3.RoomDatabase

/**
 * Platform-specific factory function resolving the [RoomDatabase.Builder] for [AppDatabase].
 *
 * Implemented across Android (with Context file paths), Desktop JVM (user home directory), iOS (sandbox document directory),
 * and Web (Wasm/JS memory or worker drivers).
 *
 * @return The preconfigured [RoomDatabase.Builder] or null if the platform environment does not support SQLite.
 */
public expect fun getDatabaseBuilder(): RoomDatabase.Builder<AppDatabase>?

/**
 * Attaches the Room 3 database to the platform-specific KMP Inspector database panel.
 * No-op on platforms where the inspector is unavailable or incompatible with the runtime.
 *
 * @param database Database to expose in the Inspector.
 * @return `Unit` after attaching the database or doing nothing on unsupported platforms.
 */
public expect fun attachInspector(database: AppDatabase)

/**
 * Safe initializer building and opening the [AppDatabase] instance.
 *
 * Catches initialization errors (such as missing native driver symbols or unsupported web workers)
 * and returns null without crashing the application host.
 *
 * @return The operational [AppDatabase] instance, or null if initialization fails.
 */
public fun createLocalDatabase(): AppDatabase? = runCatching {
  getDatabaseBuilder()
    ?.fallbackToDestructiveMigration(dropAllTables = true)
    ?.build()
    ?.also { attachInspector(it) }
}.getOrNull()
