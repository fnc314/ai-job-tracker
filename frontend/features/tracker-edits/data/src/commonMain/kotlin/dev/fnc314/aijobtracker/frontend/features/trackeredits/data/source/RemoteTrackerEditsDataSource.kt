package dev.fnc314.aijobtracker.frontend.features.trackeredits.data.source

import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEdit
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEventType
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus

/** Remote data source for querying and moderating staged [TrackerEdit] proposals. */
internal interface RemoteTrackerEditsDataSource {
  /** Fetches all pending tracker edit proposals from the remote backend. */
  suspend fun getPendingEdits(): List<TrackerEdit>

  /** Approves the tracker edit identified by [id] with an optional reviewer [note]. */
  suspend fun approveEdit(id: String, note: String?): TrackerEdit

  /** Rejects the tracker edit identified by [id] with the provided [reason]. */
  suspend fun rejectEdit(id: String, reason: String): TrackerEdit

  /** Expires stale pending tracker edits and returns the count of expired items. */
  suspend fun expireStaleEdits(): Int

  /** Modifies a proposed change item within [proposalId] at [itemIndex]. */
  suspend fun editProposedChange(
    proposalId: String,
    itemIndex: Int,
    newEventType: TrackerEventType,
    newStatusTo: TrackerStatus?,
    reason: String?,
  ): TrackerEdit
}
