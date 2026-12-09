package dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.di

import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.ApproveEditUseCase
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.EditProposedChangeUseCase
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.ExpireStaleEditsUseCase
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.LoadPendingEditsUseCase
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.RejectEditUseCase
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.impl.ApproveEditUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.impl.EditProposedChangeUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.impl.ExpireStaleEditsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.impl.LoadPendingEditsUseCaseImpl
import dev.fnc314.aijobtracker.frontend.features.trackeredits.domain.usecase.impl.RejectEditUseCaseImpl
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.factory

/**
 * Koin module declaring domain use case bindings for the tracker edits feature.
 */
public val trackerEditsDomainModule: Module = module {
  factory<ApproveEditUseCaseImpl>() bind ApproveEditUseCase::class
  factory<ExpireStaleEditsUseCaseImpl>() bind ExpireStaleEditsUseCase::class
  factory<LoadPendingEditsUseCaseImpl>() bind LoadPendingEditsUseCase::class
  factory<RejectEditUseCaseImpl>() bind RejectEditUseCase::class
  factory<EditProposedChangeUseCaseImpl>() bind EditProposedChangeUseCase::class
}
