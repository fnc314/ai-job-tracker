package dev.fnc314.aijobtracker.frontend.core.data.database

import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.waqas028.kmpinspector.room3.RoomInspector
import dev.fnc314.aijobtracker.frontend.core.data.ApplicationContextHolder

public actual fun getDatabaseBuilder(): RoomDatabase.Builder<AppDatabase>? {
  val context =
    ApplicationContextHolder.application
      ?: return null
  val appContext = context.applicationContext
  val dbFile = appContext.getDatabasePath("job_tracker.db")
  return Room.databaseBuilder<AppDatabase>(
    context = appContext,
    name = dbFile.absolutePath,
  )
}

/**
 * Attaches the Room 3 database to the KMP Inspector database panel on Android.
 *
 * @param database Database to expose in the Inspector.
 * @return `Unit` after attaching the database.
 */
public actual fun attachInspector(database: AppDatabase) {
  RoomInspector.attach(database, fileName = "job_tracker.db")
}
