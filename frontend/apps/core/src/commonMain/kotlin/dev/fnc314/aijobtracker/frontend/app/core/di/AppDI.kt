package dev.fnc314.aijobtracker.frontend.app.core.di

import dev.fnc314.aijobtracker.frontend.core.artifacts.di.coreArtifactsModule
import dev.fnc314.aijobtracker.frontend.core.auth.di.coreAuthModule
import dev.fnc314.aijobtracker.frontend.core.data.di.coreDataModule
import dev.fnc314.aijobtracker.frontend.core.logging.di.coreLoggingModule
import dev.fnc314.aijobtracker.frontend.core.network.di.coreNetworkModule
import dev.fnc314.aijobtracker.frontend.core.widgets.di.coreWidgetsModule
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.module.addJobApplicationModule
import dev.fnc314.aijobtracker.frontend.features.aiapply.module.aiApplyModule
import dev.fnc314.aijobtracker.frontend.features.companieslist.module.companiesListModule
import dev.fnc314.aijobtracker.frontend.features.companydetails.module.companyDetailsModule
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.module.documentsViewerModule
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.module.jobApplicationDetailsModule
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.module.jobApplicationsListModule
import dev.fnc314.aijobtracker.frontend.features.scrape.module.scrapeModule
import dev.fnc314.aijobtracker.frontend.features.scraperesult.module.scrapeResultModule
import dev.fnc314.aijobtracker.frontend.features.settings.module.settingsModule
import dev.fnc314.aijobtracker.frontend.features.signin.module.signInModule
import dev.fnc314.aijobtracker.frontend.features.trackeredits.module.trackerEditsModule
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Master Koin module assembling all core and feature assembly modules for the application runtime.
 */
public val appModule: Module =
  module {
    includes(
      coreArtifactsModule,
      coreAuthModule,
      coreDataModule,
      coreLoggingModule,
      coreNetworkModule,
      coreWidgetsModule,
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
