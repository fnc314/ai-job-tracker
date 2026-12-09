package dev.fnc314.aijobtracker.frontend.core.data.database

import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.waqas028.kmpinspector.Inspector
import com.waqas028.kmpinspector.room3.RoomInspector
import dev.fnc314.aijobtracker.frontend.core.data.ApplicationContextHolder
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger

/**
 * Creates the Android Room database builder using the application's database path.
 *
 * @return The configured builder, or null if the application context is unavailable.
 */
public actual fun getDatabaseBuilder(): RoomDatabase.Builder<AppDatabase>? {
  val context =
    ApplicationContextHolder.application
      ?: return null
  val appContext = context.applicationContext
  val dbFile = appContext.getDatabasePath(DATABASE_FILE_NAME)
  return Room.databaseBuilder<AppDatabase>(
    context = appContext,
    name = dbFile.absolutePath,
  )
}

/**
 * Attaches the Room 3 database to the KMP Inspector database panel on Android when enabled.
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
