package dev.fnc314.aijobtracker.frontend.app.core

import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.savedstate.serialization.SavedStateConfiguration
import dev.fnc314.aijobtracker.frontend.app.core.di.appModule
import dev.fnc314.aijobtracker.frontend.app.core.di.initApp
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.ArtifactsRepository
import dev.fnc314.aijobtracker.frontend.core.auth.AuthTokenProvider
import dev.fnc314.aijobtracker.frontend.core.auth.repository.AuthRepository
import dev.fnc314.aijobtracker.frontend.core.data.cache.CacheFreshnessTracker
import dev.fnc314.aijobtracker.frontend.core.data.database.DatabaseHolder
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettingsRepository
import dev.fnc314.aijobtracker.frontend.core.data.settings.SettingsStorage
import dev.fnc314.aijobtracker.frontend.core.data.source.DataResult
import dev.fnc314.aijobtracker.frontend.core.data.source.LocalDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.NotificationRemoteDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteRecord
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncCoordinator
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncScheduler
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncTask
import dev.fnc314.aijobtracker.frontend.core.widgets.di.ImageLoadEventListener
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.AddJobApplicationViewModel
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.AddLeadViewModel
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.JobApplicationAddApplicationRoute
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.JobApplicationAddLeadRoute
import dev.fnc314.aijobtracker.frontend.features.aiapply.ui.AiApplyRoute
import dev.fnc314.aijobtracker.frontend.features.aiapply.ui.ApplyAssistantViewModel
import dev.fnc314.aijobtracker.frontend.features.companieslist.ui.JobApplicationCompaniesRoute
import dev.fnc314.aijobtracker.frontend.features.companydetails.ui.JobApplicationCompanyDetailsRoute
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.ui.DocumentViewerRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationDetailRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationDetailViewModel
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationEventsRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.JobApplicationListRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.JobApplicationsListViewModel
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeHistoryRoute
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeRoute
import dev.fnc314.aijobtracker.frontend.features.scraperesult.ui.ScrapeResultRoute
import dev.fnc314.aijobtracker.frontend.features.settings.ui.JobApplicationSettingsRoute
import dev.fnc314.aijobtracker.frontend.features.settings.ui.SettingsViewModel
import dev.fnc314.aijobtracker.frontend.features.signin.ui.SignInRoute
import dev.fnc314.aijobtracker.frontend.features.signin.ui.SignInViewModel
import dev.fnc314.aijobtracker.frontend.features.trackeredits.ui.JobApplicationEditsRoute
import dev.fnc314.aijobtracker.frontend.features.trackeredits.ui.TrackerEditsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.compose.navigation3.EntryProviderInstaller
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.context.stopKoin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class AppGraphTest {

  private val testPlatformOverrides = module {
    single<SettingsStorage> {
      object : SettingsStorage {
        private val map = mutableMapOf<String, String>()
        override fun getString(key: String): String? = map[key]
        override fun putString(key: String, value: String) {
          map[key] = value
        }
      }
    }
    single { DatabaseHolder(null) }
    single<LocalDataSource> {
      object : LocalDataSource {
        override fun getString(key: String): String? = null
        override fun putString(key: String, value: String) {}
        override fun remove(key: String) {}
        override fun clear() {}
      }
    }
    single<RemoteDataSource> {
      object : RemoteDataSource {
        override fun observeCollection(collectionPath: String): Flow<List<RemoteRecord>> = emptyFlow()
        override suspend fun getCollection(collectionPath: String): List<RemoteRecord> = emptyList()
        override suspend fun getDocument(collectionPath: String, documentId: String): RemoteRecord? = null
        override suspend fun setDocument(
          collectionPath: String,
          documentId: String,
          record: RemoteRecord,
        ): DataResult = DataResult.Success

        override suspend fun updateDocument(
          collectionPath: String,
          documentId: String,
          record: RemoteRecord,
        ): DataResult = DataResult.Success
      }
    }
    single<AuthTokenProvider> {
      object : AuthTokenProvider {
        override suspend fun getIdToken(forceRefresh: Boolean): String? = null
      }
    }
  }

  @BeforeTest
  fun setUp() {
    Dispatchers.setMain(UnconfinedTestDispatcher())
  }

  @AfterTest
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun appModule_resolvesCoreServicesAndFeatureViewModels() {
    val app = koinApplication {
      allowOverride(true)
      modules(appModule, testPlatformOverrides)
    }
    try {
      val koin = app.koin
      assertNotNull(koin.getOrNull<SavedStateConfiguration>(), "SavedStateConfiguration must resolve")
      assertNotNull(koin.getOrNull<CacheFreshnessTracker>(), "CacheFreshnessTracker must resolve")
      assertNotNull(koin.getOrNull<BackgroundSyncCoordinator>(), "BackgroundSyncCoordinator must resolve")
      assertNotNull(koin.getOrNull<BackgroundSyncScheduler>(), "BackgroundSyncScheduler must resolve")
      val syncTasks = koin.getAll<BackgroundSyncTask>().map { it.name }.toSet()
      assertTrue("applications" in syncTasks, "ApplicationsBackgroundSyncTask must be registered")
      assertTrue("companies" in syncTasks, "CompaniesBackgroundSyncTask must be registered")
      assertNotNull(koin.getOrNull<AppSettingsRepository>(), "AppSettingsRepository must resolve")
      assertNotNull(koin.getOrNull<AuthRepository>(), "AuthRepository must resolve")
      assertNotNull(koin.getOrNull<ArtifactsRepository>(), "ArtifactsRepository must resolve")
      assertNotNull(koin.getOrNull<NotificationRemoteDataSource>(), "NotificationRemoteDataSource must resolve")
      assertNotNull(koin.getOrNull<ImageLoadEventListener>(), "ImageLoadEventListener must resolve")

      assertNotNull(koin.getOrNull<SignInViewModel>(), "SignInViewModel must resolve")
      assertNotNull(koin.getOrNull<JobApplicationsListViewModel>(), "JobApplicationsListViewModel must resolve")
      assertNotNull(koin.getOrNull<JobApplicationDetailViewModel>(), "JobApplicationDetailViewModel must resolve")
      assertNotNull(koin.getOrNull<SettingsViewModel>(), "SettingsViewModel must resolve")
      assertNotNull(koin.getOrNull<AddJobApplicationViewModel>(), "AddJobApplicationViewModel must resolve")
      assertNotNull(koin.getOrNull<AddLeadViewModel>(), "AddLeadViewModel must resolve")
      assertNotNull(koin.getOrNull<ApplyAssistantViewModel>(), "ApplyAssistantViewModel must resolve")
      assertNotNull(koin.getOrNull<TrackerEditsViewModel>(), "TrackerEditsViewModel must resolve")
    } finally {
      app.close()
    }
  }

  @OptIn(KoinExperimentalAPI::class)
  @Test
  fun appModule_providesKoinNavigation3EntriesForAllRoutes() {
    val app = koinApplication {
      allowOverride(true)
      modules(appModule, testPlatformOverrides)
    }
    try {
      val installers = app.koin.getAll<EntryProviderInstaller>()
      assertTrue(installers.isNotEmpty(), "Expected Koin Navigation 3 installers from feature modules")
      val provider = entryProvider<Any> {
        installers.forEach { installer -> installer() }
      }
      val allRoutes: List<NavKey> = listOf(
        SignInRoute,
        JobApplicationListRoute,
        JobApplicationDetailRoute(applicationId = "app-1"),
        JobApplicationEventsRoute(applicationId = "app-1"),
        JobApplicationCompaniesRoute,
        JobApplicationCompanyDetailsRoute(companyId = "acme"),
        JobApplicationSettingsRoute,
        JobApplicationAddApplicationRoute,
        JobApplicationAddLeadRoute,
        AiApplyRoute(),
        DocumentViewerRoute(applicationId = "app-1", artifactId = "cv-1"),
        JobApplicationEditsRoute,
        ScrapeRoute,
        ScrapeHistoryRoute,
        ScrapeResultRoute(postingId = "posting-1"),
      )

      allRoutes.forEach { route ->
        assertNotNull(
          provider(route),
          "Koin Navigation 3 entry provider must resolve route $route",
        )
      }
    } finally {
      app.close()
    }
  }

  @Test
  fun initApp_isIdempotentAcrossRepeatedLifecycleHooks() {
    stopKoin()
    try {
      val first = initApp {
        allowOverride(true)
        modules(testPlatformOverrides)
      }
      val second = initApp()
      assertSame(first, second, "Repeated initApp() calls must return the active Koin container")
    } finally {
      stopKoin()
    }
  }
}
