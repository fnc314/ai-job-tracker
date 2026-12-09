package dev.fnc314.aijobtracker.frontend.core.data.database

import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File

/**
 * Creates the desktop Room database builder in the user's home directory.
 *
 * @return The configured builder.
 */
public actual fun getDatabaseBuilder(): RoomDatabase.Builder<AppDatabase>? {
  val dbFile = File(System.getProperty("user.home"), ".job_tracker/$DATABASE_FILE_NAME")
  dbFile.parentFile?.mkdirs()
  return Room.databaseBuilder<AppDatabase>(
    name = dbFile.absolutePath,
  ).setDriver(BundledSQLiteDriver())
}

/**
 * Skips attaching the Room database to KMP Inspector on desktop.
 *
 * @param database Database that would be exposed in the Inspector.
 * @return `false` because the desktop Inspector artifact is unsupported by this runtime.
 */
public actual fun attachInspector(database: AppDatabase): Boolean {
  // No-op: the desktop Inspector artifact requires Java 25; this app runs on Java 21.
  return false
}
