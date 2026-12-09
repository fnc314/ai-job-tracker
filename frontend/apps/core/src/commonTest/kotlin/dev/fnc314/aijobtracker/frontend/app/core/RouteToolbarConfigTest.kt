package dev.fnc314.aijobtracker.frontend.app.core

import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarConfig
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.JobApplicationAddApplicationRoute
import dev.fnc314.aijobtracker.frontend.features.addjobapplication.ui.JobApplicationAddLeadRoute
import dev.fnc314.aijobtracker.frontend.features.aiapply.ui.AiApplyRoute
import dev.fnc314.aijobtracker.frontend.features.companieslist.ui.JobApplicationCompaniesRoute
import dev.fnc314.aijobtracker.frontend.features.companydetails.ui.JobApplicationCompanyDetailsRoute
import dev.fnc314.aijobtracker.frontend.features.documentsviewer.ui.DocumentViewerRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationDetailRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui.JobApplicationEventsRoute
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.JobApplicationListRoute
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeHistoryRoute
import dev.fnc314.aijobtracker.frontend.features.scrape.ui.ScrapeRoute
import dev.fnc314.aijobtracker.frontend.features.scraperesult.ui.ScrapeResultRoute
import dev.fnc314.aijobtracker.frontend.features.settings.ui.JobApplicationSettingsRoute
import dev.fnc314.aijobtracker.frontend.features.signin.ui.SignInRoute
import dev.fnc314.aijobtracker.frontend.features.trackeredits.ui.JobApplicationEditsRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class RouteToolbarConfigTest {

  @Test
  fun topLevelRoutes_exposeSettingsAndNavigationChromeWithoutBackButton() {
    val standardTopLevel: List<JobApplicationsTrackerNavKey> = listOf(
      JobApplicationListRoute,
      JobApplicationCompaniesRoute,
      AiApplyRoute(),
    )

    standardTopLevel.forEach { route ->
      assertNotNull(route.titleRes)
      assertEquals(ToolbarConfig.TopLevel, route.toolbarConfig, "Unexpected ToolbarConfig for $route")
      assertFalse(route.toolbarConfig.showBackButton)
      assertTrue(route.toolbarConfig.showSettingsIcon)
      assertTrue(route.toolbarConfig.showNavigationChrome)
      assertFalse(route.toolbarConfig.supportsCustomActions)
    }

    assertNotNull(ScrapeRoute.titleRes)
    assertEquals(ToolbarConfig.TopLevelWithCustomActions, ScrapeRoute.toolbarConfig)
    assertFalse(ScrapeRoute.toolbarConfig.showBackButton)
    assertTrue(ScrapeRoute.toolbarConfig.showSettingsIcon)
    assertTrue(ScrapeRoute.toolbarConfig.showNavigationChrome)
    assertTrue(ScrapeRoute.toolbarConfig.supportsCustomActions)
  }

  @Test
  fun detailAndSettingsRoutes_exposeBackButtonWithoutNavigationChrome() {
    val detailRoutes: List<JobApplicationsTrackerNavKey> = listOf(
      JobApplicationDetailRoute("app-1"),
      JobApplicationEventsRoute("app-1"),
      JobApplicationCompanyDetailsRoute("acme"),
      JobApplicationSettingsRoute,
      JobApplicationAddApplicationRoute,
      JobApplicationAddLeadRoute,
      JobApplicationEditsRoute,
      ScrapeResultRoute("posting-1"),
    )

    detailRoutes.forEach { route ->
      assertNotNull(route.titleRes)
      assertEquals(ToolbarConfig.Detail, route.toolbarConfig, "Unexpected ToolbarConfig for $route")
      assertTrue(route.toolbarConfig.showBackButton)
      assertFalse(route.toolbarConfig.showSettingsIcon)
      assertFalse(route.toolbarConfig.showNavigationChrome)
      assertFalse(route.toolbarConfig.supportsCustomActions)
    }
  }

  @Test
  fun customActionDetailRoutes_enableCustomActionSlotAndBackButton() {
    val customDetailRoutes: List<JobApplicationsTrackerNavKey> = listOf(
      DocumentViewerRoute("app-1", "cv-1"),
      ScrapeHistoryRoute,
    )

    customDetailRoutes.forEach { route ->
      assertNotNull(route.titleRes)
      assertEquals(ToolbarConfig.DetailWithCustomActions, route.toolbarConfig)
      assertTrue(route.toolbarConfig.showBackButton)
      assertFalse(route.toolbarConfig.showSettingsIcon)
      assertFalse(route.toolbarConfig.showNavigationChrome)
      assertTrue(route.toolbarConfig.supportsCustomActions)
    }
  }

  @Test
  fun signInRoute_hidesBackButtonSettingsAndNavigationChrome() {
    assertNotNull(SignInRoute.titleRes)
    assertEquals(ToolbarConfig.Bare, SignInRoute.toolbarConfig)
    assertFalse(SignInRoute.toolbarConfig.showBackButton)
    assertFalse(SignInRoute.toolbarConfig.showSettingsIcon)
    assertFalse(SignInRoute.toolbarConfig.showNavigationChrome)
    assertFalse(SignInRoute.toolbarConfig.supportsCustomActions)
  }
}
