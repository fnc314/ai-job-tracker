package dev.fnc314.aijobtracker.frontend.core.data.database

import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.waqas028.kmpinspector.room3.RoomInspector
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

@OptIn(ExperimentalForeignApi::class)
public actual fun getDatabaseBuilder(): RoomDatabase.Builder<AppDatabase>? {
  val documentDirectory = NSFileManager.defaultManager.URLForDirectory(
    directory = NSDocumentDirectory,
    inDomain = NSUserDomainMask,
    appropriateForURL = null,
    create = false,
    error = null,
  )
  val dbFilePath = "${documentDirectory?.path}/job_tracker.db"
  return Room.databaseBuilder<AppDatabase>(
    name = dbFilePath,
  ).setDriver(BundledSQLiteDriver())
}

/**
 * Attaches the Room 3 database to the KMP Inspector database panel on iOS.
 *
 * @param database Database to expose in the Inspector.
 * @return `Unit` after attaching the database.
 */
public actual fun attachInspector(database: AppDatabase) {
  RoomInspector.attach(database, fileName = "job_tracker.db")
}
