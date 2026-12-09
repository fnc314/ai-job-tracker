package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase

import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEvent
import dev.fnc314.aijobtracker.frontend.core.data.repository.UseCase

/**
 * Use case appending an immutable audit event to an application's event subcollection.
 */
public fun interface RecordEventUseCase : UseCase<RecordEventUseCase.Params, OperationResult<String>> {

  /**
   * Parameter carrier containing the [TrackerEvent] to persist.
   *
   * @property event The audit event model.
   */
  public data class Params(public val event: TrackerEvent)
}
