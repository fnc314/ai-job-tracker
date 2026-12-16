package dev.fnc314.aijobtracker.frontend.features.trackeredits.data.source

import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEdit

/** Local cache data source for pending [TrackerEdit] proposals. */
internal interface LocalTrackerEditsDataSource {
  /** Returns all currently cached pending tracker edits. */
  suspend fun getPendingEdits(): List<TrackerEdit>

  /** Replaces the cached pending tracker edits with [edits]. */
  suspend fun savePendingEdits(edits: List<TrackerEdit>)

  /** Removes the cached tracker edit matching [id]. */
  suspend fun removeEdit(id: String)

  /** Updates an existing cached tracker edit or appends [edit] if absent. */
  suspend fun updateEdit(edit: TrackerEdit)
}
