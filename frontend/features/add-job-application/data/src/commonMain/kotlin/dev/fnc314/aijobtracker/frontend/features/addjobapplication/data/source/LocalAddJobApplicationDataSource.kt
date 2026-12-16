package dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.source

import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEvent

/** Local persistence data source for newly created job applications and tracker events. */
internal interface LocalAddJobApplicationDataSource {
  /** Persists [application] to the local cache. */
  suspend fun saveJobApplication(application: JobApplication)

  /** Records a tracker [event] locally. */
  suspend fun recordEvent(event: TrackerEvent)
}
