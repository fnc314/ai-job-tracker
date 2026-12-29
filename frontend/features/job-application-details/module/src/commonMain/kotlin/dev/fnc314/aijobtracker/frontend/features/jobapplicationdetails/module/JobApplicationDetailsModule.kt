package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.module

import androidx.compose.runtime.collectAsState
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettingsRepository
import dev.fnc314.aijobtracker.frontend.core.navigation.CompanyId
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.data.repository.createJobApplicationDetailsRepository
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.createGetArtifactSignedUrlUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.createGetEventsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.createLoadArtifactsUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.createLoadCompaniesUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.createLoadJobApplicationUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.createRecordEventUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.domain.usecase.createUpdateApplicationStatusUseCase
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationDetailRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationDetailViewModel
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationDetailsScreen
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationEventsRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationEventsScreen
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

/**
 * Top-level Koin dependency injection module assembling the job-application-details feature.
 */
@OptIn(KoinExperimentalAPI::class)
public val jobApplicationDetailsModule: Module = module {
  single { createJobApplicationDetailsRepository(get(), get(), get(), get()) }
  factory { createGetArtifactSignedUrlUseCase(get()) }
  factory { createGetEventsUseCase(get()) }
  factory { createLoadArtifactsUseCase(get()) }
  factory { createLoadCompaniesUseCase(get()) }
  factory { createLoadJobApplicationUseCase(get()) }
  factory { createRecordEventUseCase(get()) }
  factory { createUpdateApplicationStatusUseCase(get()) }
  viewModelOf(::JobApplicationDetailViewModel)
  navigation<JobApplicationDetailRoute> { key ->
    val navigator = LocalAppNavigator.current
    val settingsRepository = koinInject<AppSettingsRepository>()
    val settings = settingsRepository.settings.collectAsState().value
    JobApplicationDetailsScreen(
      applicationId = key.applicationId,
      onNavigateBack = navigator::popBackStack,
      onShowEvents = { navigator.navigate(JobApplicationEventsRoute(key.applicationId)) },
      onCompanyClick = { companyId -> navigator.navigateToCompanyDetails(CompanyId(companyId)) },
      settings = settings,
      viewModel = koinViewModel(),
    )
  }
  navigation<JobApplicationEventsRoute> { key ->
    JobApplicationEventsScreen(
      applicationId = key.applicationId,
      viewModel = koinViewModel(),
    )
  }
}
