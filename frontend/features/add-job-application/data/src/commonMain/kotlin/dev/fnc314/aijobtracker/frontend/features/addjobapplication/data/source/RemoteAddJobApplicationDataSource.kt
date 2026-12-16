package dev.fnc314.aijobtracker.frontend.features.addjobapplication.data.source

import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEvent

/** Remote data source for persisting newly created job applications and tracker events. */
internal interface RemoteAddJobApplicationDataSource {
  /** Persists [application] remotely and returns its identifier. */
  suspend fun saveJobApplication(application: JobApplication): String

  /** Records a tracker [event] remotely and returns its identifier. */
  suspend fun recordEvent(event: TrackerEvent): String
}
