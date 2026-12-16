package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase

import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.repository.JobApplicationDetailsRepository
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.impl.GetArtifactSignedUrlUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.impl.GetEventsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.impl.LoadArtifactsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.impl.LoadCompaniesUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.impl.LoadJobApplicationUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.impl.RecordEventUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.impl.UpdateApplicationStatusUseCaseImpl

/**
 * Creates a [GetArtifactSignedUrlUseCase] backed by [repository].
 *
 * @param repository Repository providing signed artifact URLs.
 */
public fun createGetArtifactSignedUrlUseCase(
  repository: JobApplicationDetailsRepository,
): GetArtifactSignedUrlUseCase = GetArtifactSignedUrlUseCaseImpl(repository)

/**
 * Creates a [GetEventsUseCase] backed by [repository].
 *
 * @param repository Repository providing tracker events.
 */
public fun createGetEventsUseCase(repository: JobApplicationDetailsRepository): GetEventsUseCase =
  GetEventsUseCaseImpl(repository)

/**
 * Creates a [LoadArtifactsUseCase] backed by [repository].
 *
 * @param repository Repository providing application artifacts.
 */
public fun createLoadArtifactsUseCase(repository: JobApplicationDetailsRepository): LoadArtifactsUseCase =
  LoadArtifactsUseCaseImpl(repository)

/**
 * Creates a [LoadCompaniesUseCase] backed by [repository].
 *
 * @param repository Repository providing company details.
 */
public fun createLoadCompaniesUseCase(repository: JobApplicationDetailsRepository): LoadCompaniesUseCase =
  LoadCompaniesUseCaseImpl(repository)

/**
 * Creates a [LoadJobApplicationUseCase] backed by [repository].
 *
 * @param repository Repository providing job application details.
 */
public fun createLoadJobApplicationUseCase(repository: JobApplicationDetailsRepository): LoadJobApplicationUseCase =
  LoadJobApplicationUseCaseImpl(repository)

/**
 * Creates a [RecordEventUseCase] backed by [repository].
 *
 * @param repository Repository recording tracker events.
 */
public fun createRecordEventUseCase(repository: JobApplicationDetailsRepository): RecordEventUseCase =
  RecordEventUseCaseImpl(repository)

/**
 * Creates an [UpdateApplicationStatusUseCase] backed by [repository].
 *
 * @param repository Repository updating application statuses.
 */
public fun createUpdateApplicationStatusUseCase(
  repository: JobApplicationDetailsRepository,
): UpdateApplicationStatusUseCase = UpdateApplicationStatusUseCaseImpl(repository)
