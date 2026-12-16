package dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase

import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.repository.TrackerEditsRepository
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.impl.ApproveEditUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.impl.EditProposedChangeUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.impl.ExpireStaleEditsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.impl.LoadPendingEditsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.impl.RejectEditUseCaseImpl

/**
 * Creates an [ApproveEditUseCase] backed by [repository].
 *
 * @param repository Repository approving pending edits.
 */
public fun createApproveEditUseCase(repository: TrackerEditsRepository): ApproveEditUseCase =
  ApproveEditUseCaseImpl(repository)

/**
 * Creates an [EditProposedChangeUseCase] backed by [repository].
 *
 * @param repository Repository updating proposed edits.
 */
public fun createEditProposedChangeUseCase(repository: TrackerEditsRepository): EditProposedChangeUseCase =
  EditProposedChangeUseCaseImpl(repository)

/**
 * Creates an [ExpireStaleEditsUseCase] backed by [repository].
 *
 * @param repository Repository expiring stale edits.
 */
public fun createExpireStaleEditsUseCase(repository: TrackerEditsRepository): ExpireStaleEditsUseCase =
  ExpireStaleEditsUseCaseImpl(repository)

/**
 * Creates a [LoadPendingEditsUseCase] backed by [repository].
 *
 * @param repository Repository loading pending edits.
 */
public fun createLoadPendingEditsUseCase(repository: TrackerEditsRepository): LoadPendingEditsUseCase =
  LoadPendingEditsUseCaseImpl(repository)

/**
 * Creates a [RejectEditUseCase] backed by [repository].
 *
 * @param repository Repository rejecting pending edits.
 */
public fun createRejectEditUseCase(repository: TrackerEditsRepository): RejectEditUseCase =
  RejectEditUseCaseImpl(repository)
