package dev.fnc314.aijobtracker.frontend.core.data.database

import androidx.room3.RoomDatabase

/**
 * Returns no Room database builder because web JavaScript storage is unavailable in this target.
 *
 * @return `null` because the database is unsupported on this target.
 */
public actual fun getDatabaseBuilder(): RoomDatabase.Builder<AppDatabase>? = null

/**
 * Skips attaching the Room database to KMP Inspector on JavaScript.
 *
 * @param database Database that would be exposed in the Inspector.
 * @return `false` because KMP Inspector does not support web targets.
 */
public actual fun attachInspector(database: AppDatabase): Boolean {
  // No-op: kmp-inspector does not support web targets
  return false
}
