package dev.fnc314.aijobtracker.frontend.features.trackeredits.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.data.factory.Factory
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEdit
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEditState
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEventType
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.features.trackeredits.data.source.RemoteTrackerEditsDataSource

/** Default [RemoteTrackerEditsDataSource] implementation backed by [RemoteDataSource]. */
internal class RemoteTrackerEditsDataSourceImpl(private val remoteDataSource: RemoteDataSource) :
  RemoteTrackerEditsDataSource {
  override suspend fun getPendingEdits(): List<TrackerEdit> = emptyList<TrackerEdit>().also {
    AppLogger.d(TAG) { "getPendingEdits count=0 source=${remoteDataSource::class.simpleName}" }
  }

  override suspend fun approveEdit(id: String, note: String?): TrackerEdit {
    AppLogger.d(TAG) { "approveEdit id=$id" }
    return Factory.createTrackerEdit(
      id = id,
      state = TrackerEditState.APPROVED,
    )
  }

  override suspend fun rejectEdit(id: String, reason: String): TrackerEdit {
    AppLogger.d(TAG) { "rejectEdit id=$id" }
    return Factory.createTrackerEdit(
      id = id,
      state = TrackerEditState.REJECTED,
    )
  }

  override suspend fun expireStaleEdits(): Int = 0.also {
    AppLogger.d(TAG) { "expireStaleEdits count=0" }
  }

  override suspend fun editProposedChange(
    proposalId: String,
    itemIndex: Int,
    newEventType: TrackerEventType,
    newStatusTo: TrackerStatus?,
    reason: String?,
  ): TrackerEdit {
    AppLogger.d(TAG) { "editProposedChange proposalId=$proposalId itemIndex=$itemIndex" }
    return Factory.createTrackerEdit(
      id = proposalId,
      state = TrackerEditState.PENDING,
    )
  }

  private companion object {
    private const val TAG = "RemoteTrackerEditsDS"
  }
}
