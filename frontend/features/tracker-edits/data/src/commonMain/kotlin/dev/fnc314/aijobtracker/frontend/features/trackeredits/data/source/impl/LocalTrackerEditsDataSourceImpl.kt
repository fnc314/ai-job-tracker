package dev.fnc314.aijobtracker.frontend.features.trackeredits.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEdit
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.features.trackeredits.data.source.LocalTrackerEditsDataSource

/** In-memory [LocalTrackerEditsDataSource] implementation caching pending tracker edits. */
internal class LocalTrackerEditsDataSourceImpl : LocalTrackerEditsDataSource {
  private val edits = mutableListOf<TrackerEdit>()

  override suspend fun getPendingEdits(): List<TrackerEdit> = edits.toList().also {
    AppLogger.d(TAG) { "getPendingEdits count=${it.size}" }
  }

  override suspend fun savePendingEdits(edits: List<TrackerEdit>) {
    this.edits.clear()
    this.edits.addAll(edits)
    AppLogger.d(TAG) { "savePendingEdits count=${edits.size}" }
  }

  override suspend fun removeEdit(id: String) {
    edits.removeAll { it.id == id }
    AppLogger.d(TAG) { "removeEdit id=$id" }
  }

  override suspend fun updateEdit(edit: TrackerEdit) {
    val index = edits.indexOfFirst { it.id == edit.id }
    if (index >= 0) {
      edits[index] = edit
    } else {
      edits.add(edit)
    }
    AppLogger.d(TAG) { "updateEdit id=${edit.id} state=${edit.state}" }
  }

  private companion object {
    private const val TAG = "LocalTrackerEditsDS"
  }
}
