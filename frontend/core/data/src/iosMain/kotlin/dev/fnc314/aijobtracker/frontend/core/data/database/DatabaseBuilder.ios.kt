package dev.fnc314.aijobtracker.frontend.core.data.database

import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.waqas028.kmpinspector.Inspector
import com.waqas028.kmpinspector.room3.RoomInspector
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

/**
 * Creates the iOS Room database builder using the application's document directory.
 *
 * @return The configured builder.
 */
@OptIn(ExperimentalForeignApi::class)
public actual fun getDatabaseBuilder(): RoomDatabase.Builder<AppDatabase>? {
  val documentDirectory = NSFileManager.defaultManager.URLForDirectory(
    directory = NSDocumentDirectory,
    inDomain = NSUserDomainMask,
    appropriateForURL = null,
    create = false,
    error = null,
  )
  val dbFilePath = "${documentDirectory?.path}/$DATABASE_FILE_NAME"
  return Room.databaseBuilder<AppDatabase>(
    name = dbFilePath,
  ).setDriver(BundledSQLiteDriver())
}

/**
 * Attaches the Room 3 database to the KMP Inspector database panel on iOS when enabled.
 *
 * @param database Database to expose in the Inspector.
 * @return `true` if attached, or `false` if the KMP Inspector is disabled.
 */
public actual fun attachInspector(database: AppDatabase): Boolean {
  if (!Inspector.enabled) {
    AppLogger.d("DatabaseInspector") {
      "Skipping Room inspector attach because KMP Inspector is disabled"
    }
    return false
  }
  RoomInspector.attach(database = database, fileName = DATABASE_FILE_NAME)
  AppLogger.d("DatabaseInspector") { "Attached Room 3 database to KMP Inspector" }
  return true
}
