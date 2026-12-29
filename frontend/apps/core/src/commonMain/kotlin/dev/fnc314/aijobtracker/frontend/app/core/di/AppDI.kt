package dev.fnc314.aijobtracker.frontend.app.core.di

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import dev.fnc314.aijobtracker.frontend.core.artifacts.di.coreArtifactsModule
import dev.fnc314.aijobtracker.frontend.core.auth.di.coreAuthModule
import dev.fnc314.aijobtracker.frontend.core.data.di.coreDataModule
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncCoordinator
import dev.fnc314.aijobtracker.frontend.core.logging.di.coreLoggingModule
import dev.fnc314.aijobtracker.frontend.core.network.di.coreNetworkModule
import dev.fnc314.aijobtracker.frontend.core.remoteconfig.di.coreRemoteConfigModule
import dev.fnc314.aijobtracker.frontend.core.widgets.di.coreWidgetsModule
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.module.addJobApplicationModule
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.JobApplicationAddApplicationRoute
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.JobApplicationAddLeadRoute
import dev.fnc314.aijobtracker.frontend.features.aiapply.module.aiApplyModule
import dev.fnc314.aijobtracker.frontend.features.aiapply.ui.AiApplyRoute
import dev.fnc314.aijobtracker.frontend.features.companieslist.module.companiesListModule
import dev.fnc314.aijobtracker.frontend.features.companieslist.ui.JobApplicationCompaniesRoute
import dev.fnc314.aijobtracker.frontend.features.companydetails.module.companyDetailsModule
import dev.fnc314.aijobtracker.frontend.features.companydetails.ui.JobApplicationCompanyDetailsRoute
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.module.documentsViewerModule
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.ui.DocumentViewerRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.module.jobApplicationDetailsModule
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationDetailRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationEventsRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.module.jobApplicationsListModule
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.JobApplicationListRoute
import dev.fnc314.aijobtracker.frontend.features.scrape.module.scrapeModule
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeHistoryRoute
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeRoute
import dev.fnc314.aijobtracker.frontend.features.scraperesult.module.scrapeResultModule
import dev.fnc314.aijobtracker.frontend.features.scraperesult.ui.ScrapeResultRoute
import dev.fnc314.aijobtracker.frontend.features.settings.module.settingsModule
import dev.fnc314.aijobtracker.frontend.features.settings.ui.JobApplicationSettingsRoute
import dev.fnc314.aijobtracker.frontend.features.signin.module.signInModule
import dev.fnc314.aijobtracker.frontend.features.signin.ui.SignInRoute
import dev.fnc314.aijobtracker.frontend.features.trackeredits.module.trackerEditsModule
import dev.fnc314.aijobtracker.frontend.features.trackeredits.ui.JobApplicationEditsRoute
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import org.koin.core.Koin
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module
import org.koin.mp.KoinPlatformTools

private fun createNavigationSavedStateConfig(): SavedStateConfiguration = SavedStateConfiguration {
  serializersModule = SerializersModule {
    polymorphic(NavKey::class) {
      subclass(SignInRoute::class, SignInRoute.serializer())
      subclass(JobApplicationListRoute::class, JobApplicationListRoute.serializer())
      subclass(JobApplicationCompaniesRoute::class, JobApplicationCompaniesRoute.serializer())
      subclass(JobApplicationCompanyDetailsRoute::class, JobApplicationCompanyDetailsRoute.serializer())
      subclass(JobApplicationDetailRoute::class, JobApplicationDetailRoute.serializer())
      subclass(JobApplicationEventsRoute::class, JobApplicationEventsRoute.serializer())
      subclass(JobApplicationAddApplicationRoute::class, JobApplicationAddApplicationRoute.serializer())
      subclass(JobApplicationAddLeadRoute::class, JobApplicationAddLeadRoute.serializer())
      subclass(JobApplicationSettingsRoute::class, JobApplicationSettingsRoute.serializer())
      subclass(JobApplicationEditsRoute::class, JobApplicationEditsRoute.serializer())
      subclass(AiApplyRoute::class, AiApplyRoute.serializer())
      subclass(ScrapeRoute::class, ScrapeRoute.serializer())
      subclass(ScrapeHistoryRoute::class, ScrapeHistoryRoute.serializer())
      subclass(ScrapeResultRoute::class, ScrapeResultRoute.serializer())
      subclass(DocumentViewerRoute::class, DocumentViewerRoute.serializer())
    }
  }
}

/**
 * Master Koin module assembling all core and feature assembly modules for the application runtime.
 *
 * Also provides the application-level polymorphic [SavedStateConfiguration] for Navigation 3 back
 * stack state restoration, ensuring `:apps:core` owns a DSL definition so the Koin Compiler Plugin
 * runs full compile-time graph verification at the application entry point.
 */
public val appModule: Module =
  module {
    single<SavedStateConfiguration> { createNavigationSavedStateConfig() }
    single<BackgroundSyncCoordinator> {
      BackgroundSyncCoordinator(
        authTokenProvider = get(),
        appSettingsRepository = get(),
        cacheFreshness = get(),
        tasks = getAll(),
        clock = get(),
      )
    }
    includes(
      coreArtifactsModule,
      coreAuthModule,
      coreDataModule,
      coreLoggingModule,
      coreNetworkModule,
      coreRemoteConfigModule,
      coreWidgetsModule,
      platformSyncModule(),
      // Feature Modules
      signInModule,
      settingsModule,
      addJobApplicationModule,
      aiApplyModule,
      documentsViewerModule,
      trackerEditsModule,
      jobApplicationsListModule,
      jobApplicationDetailsModule,
      companiesListModule,
      companyDetailsModule,
      scrapeModule,
      scrapeResultModule,
    )
  }

/**
 * Initializes the shared Koin dependency graph for the application.
 *
 * Safe to call from multiple platform lifecycle entry points (Android `Application.onCreate()`,
 * iOS `AppDelegate` / notification lifecycle hooks and `MainViewController()`, desktop `main()`,
 * and web `main()`). If Koin is already started in the current process, returns the existing
 * [Koin] container without re-starting.
 *
 * @param platformConfig Optional platform-specific Koin configuration block (e.g.
 *   `androidContext(this)` on Android or platform notification/lifecycle bindings on iOS).
 * @return The active [Koin] container instance.
 */
public fun initApp(platformConfig: KoinAppDeclaration? = null): Koin {
  val existing = KoinPlatformTools.defaultContext().getOrNull()
  if (existing != null) {
    return existing
  }
  return startKoin {
    platformConfig?.invoke(this)
    modules(appModule)
  }.koin
}
