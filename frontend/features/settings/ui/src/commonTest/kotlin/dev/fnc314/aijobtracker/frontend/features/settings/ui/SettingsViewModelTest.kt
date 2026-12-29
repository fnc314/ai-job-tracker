package dev.fnc314.aijobtracker.frontend.features.settings.ui

import dev.fnc314.aijobtracker.frontend.core.data.model.DeviceRegistrationStatus
import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringWeights
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppIconVariant
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettings
import dev.fnc314.aijobtracker.frontend.core.data.settings.UiMode
import dev.fnc314.aijobtracker.frontend.core.navigation.NavBackStackBehavior
import dev.fnc314.aijobtracker.frontend.features.settings.domain.repository.SettingsRepository
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.DeregisterDeviceNotificationsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.ObserveScoringWeightsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.ObserveSettingsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.RefreshScoringWeightsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.RegisterDeviceNotificationsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.ResetScoringWeightsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.UpdateScoringWeightsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.UpdateSettingsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class SettingsViewModelTest {
  private val testDispatcher = StandardTestDispatcher()

  private class FakeSettingsRepository(initial: AppSettings = AppSettings()) : SettingsRepository {
    private val _settings = MutableStateFlow(initial)
    override val settings: StateFlow<AppSettings> = _settings

    override fun updateSettings(newSettings: AppSettings) {
      _settings.value = newSettings
    }
  }

  private fun createViewModel(
    repo: FakeSettingsRepository = FakeSettingsRepository(),
    persistedFlow: MutableStateFlow<ScoringWeights> = MutableStateFlow(ScoringWeights.DEFAULT),
  ): SettingsViewModel = SettingsViewModel(
    observeSettingsUseCase = ObserveSettingsUseCase { repo.settings },
    updateSettingsUseCase = UpdateSettingsUseCase { repo.updateSettings(it) },
    signOutUseCase = { Result.success(Unit) },
    deregisterDeviceNotificationsUseCase = DeregisterDeviceNotificationsUseCase { true },
    registerDeviceNotificationsUseCase = RegisterDeviceNotificationsUseCase { true },
    observeScoringWeightsUseCase = ObserveScoringWeightsUseCase { persistedFlow },
    updateScoringWeightsUseCase =
    UpdateScoringWeightsUseCase { weights ->
      persistedFlow.value = weights
      Result.success(weights)
    },
    resetScoringWeightsUseCase =
    ResetScoringWeightsUseCase {
      persistedFlow.value = ScoringWeights.DEFAULT
      Result.success(ScoringWeights.DEFAULT)
    },
    refreshScoringWeightsUseCase =
    RefreshScoringWeightsUseCase {
      Result.success(persistedFlow.value)
    },
  )

  @BeforeTest
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @AfterTest
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun testInitialUiState_EmitsContentMatchingRepository() = runTest(testDispatcher) {
    val repo =
      FakeSettingsRepository(
        AppSettings(
          uiMode = UiMode.SYSTEM,
          seedColorHex = "#2F5597",
          backgroundSyncEnabled = false,
          backgroundSyncIntervalMinutes = 60,
        ),
      )
    val viewModel = createViewModel(repo = repo)

    val state = viewModel.uiState.first { it is SettingsUiState.Content }
    assertIs<SettingsUiState.Content>(state)
    assertEquals(UiMode.SYSTEM, state.model.uiMode)
    assertEquals("#2F5597", state.model.seedColorHex)
    assertEquals(false, state.model.isSystemDark)
    assertEquals(false, state.model.backgroundSyncEnabled)

    viewModel.onIntent(SettingsUiIntent.ChangeNavBackStackBehavior(NavBackStackBehavior.ADD))
    assertEquals(NavBackStackBehavior.ADD, repo.settings.value.navBackStackBehavior)
    assertEquals(60, state.model.backgroundSyncIntervalMinutes)
  }

  @Test
  fun `given background sync is disabled when toggled on then preference and UI state update`() =
    runTest(testDispatcher) {
      val repo = FakeSettingsRepository(AppSettings(backgroundSyncEnabled = false))
      val viewModel = createViewModel(repo = repo)

      viewModel.onIntent(SettingsUiIntent.ToggleBackgroundSync(enabled = true))
      testDispatcher.scheduler.advanceUntilIdle()

      assertEquals(true, repo.settings.value.backgroundSyncEnabled)
      val state = viewModel.uiState.first { it is SettingsUiState.Content && it.model.backgroundSyncEnabled }
      assertIs<SettingsUiState.Content>(state)
      assertEquals(true, state.model.backgroundSyncEnabled)
    }

  @Test
  fun `given supported interval when changed then preference updates`() = runTest(testDispatcher) {
    val repo = FakeSettingsRepository(AppSettings(backgroundSyncIntervalMinutes = 15))
    val viewModel = createViewModel(repo = repo)

    viewModel.onIntent(SettingsUiIntent.ChangeBackgroundSyncInterval(intervalMinutes = 60))
    testDispatcher.scheduler.advanceUntilIdle()

    assertEquals(60, repo.settings.value.backgroundSyncIntervalMinutes)
    val state = viewModel.uiState.first {
      it is SettingsUiState.Content && it.model.backgroundSyncIntervalMinutes == 60
    }
    assertIs<SettingsUiState.Content>(state)
    assertEquals(60, state.model.backgroundSyncIntervalMinutes)
  }

  @Test
  fun `given an unsupported sync interval when changed then existing preference is preserved`() =
    runTest(testDispatcher) {
      val repo = FakeSettingsRepository(AppSettings(backgroundSyncIntervalMinutes = 30))
      val viewModel = createViewModel(repo = repo)

      viewModel.onIntent(SettingsUiIntent.ChangeBackgroundSyncInterval(intervalMinutes = 45))
      testDispatcher.scheduler.advanceUntilIdle()

      assertEquals(30, repo.settings.value.backgroundSyncIntervalMinutes)
    }

  @Test
  fun testIntent_ChangeUiModeUpdatesRepositoryAndState() = runTest(testDispatcher) {
    val viewModel = createViewModel()

    viewModel.onIntent(SettingsUiIntent.ChangeUiMode(UiMode.DARK))
    testDispatcher.scheduler.advanceUntilIdle()

    val state = viewModel.uiState.first { it is SettingsUiState.Content && it.model.isSystemDark }
    assertIs<SettingsUiState.Content>(state)
    assertEquals(UiMode.DARK, state.model.uiMode)
    assertEquals(true, state.model.isSystemDark)
  }

  @Test
  fun testIntent_ChangeSeedColorUpdatesRepositoryAndState() = runTest(testDispatcher) {
    val viewModel = createViewModel()

    viewModel.onIntent(SettingsUiIntent.ChangeSeedColor(hex = "#FF5722"))
    testDispatcher.scheduler.advanceUntilIdle()

    val state = viewModel.uiState.first { it is SettingsUiState.Content && it.model.seedColorHex == "#FF5722" }
    assertIs<SettingsUiState.Content>(state)
    assertEquals("#FF5722", state.model.seedColorHex)
  }

  @Test
  fun testIntent_ClickBackEmitsNavigateBack() = runTest(testDispatcher) {
    val viewModel = createViewModel()

    viewModel.onIntent(SettingsUiIntent.ClickBack)
    testDispatcher.scheduler.advanceUntilIdle()

    val state = viewModel.uiState.first { it is SettingsUiState.NavigateBack }
    assertEquals(SettingsUiState.NavigateBack, state)
  }

  @Test
  fun testIntent_RegisterNotificationsUpdatesState() = runTest(testDispatcher) {
    val viewModel = createViewModel()

    viewModel.onIntent(SettingsUiIntent.RegisterNotifications)
    testDispatcher.scheduler.advanceUntilIdle()

    val state =
      viewModel.uiState.first {
        it is SettingsUiState.Content &&
          it.model.notificationStatus ==
          DeviceNotificationUiState.Settled(DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_ACTIVE)
      }
    assertIs<SettingsUiState.Content>(state)
    assertEquals(
      DeviceNotificationUiState.Settled(DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_ACTIVE),
      state.model.notificationStatus,
    )
  }

  @Test
  fun testIntent_DeregisterNotificationsUpdatesState() = runTest(testDispatcher) {
    val viewModel = createViewModel()

    viewModel.onIntent(SettingsUiIntent.DeregisterNotifications)
    testDispatcher.scheduler.advanceUntilIdle()

    val state =
      viewModel.uiState.first {
        it is SettingsUiState.Content &&
          it.model.notificationStatus ==
          DeviceNotificationUiState.Settled(DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_DEREGISTERED)
      }
    assertIs<SettingsUiState.Content>(state)
    assertEquals(
      DeviceNotificationUiState.Settled(DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_DEREGISTERED),
      state.model.notificationStatus,
    )
  }

  @Test
  fun testIntent_ScoringWeightsAutoBalanceDestinationEditsSaveAndReset() = runTest(testDispatcher) {
    val persistedFlow = MutableStateFlow(ScoringWeights.DEFAULT)
    val viewModel = createViewModel(persistedFlow = persistedFlow)

    // Update dimensions off-sum, then auto-balance
    viewModel.onIntent(SettingsUiIntent.UpdateDimensionWeights(0.60, 0.20, 0.20, 0.20))
    viewModel.onIntent(SettingsUiIntent.AutoBalanceDimensionWeights)
    viewModel.onIntent(SettingsUiIntent.ToggleLocationOverride(true))
    viewModel.onIntent(SettingsUiIntent.UpdateMaxLocationPenalty(10))
    viewModel.onIntent(
      SettingsUiIntent.AddDestinationToTier(LocationDestinationBucket.PROGRESSIVE_ISLANDS, "Raleigh"),
    )
    viewModel.onIntent(
      SettingsUiIntent.MoveDestinationTier(
        LocationDestinationBucket.TIER_2,
        LocationDestinationBucket.TIER_1,
        "denver",
      ),
    )
    testDispatcher.scheduler.advanceUntilIdle()

    val draftState =
      viewModel.uiState.first {
        it is SettingsUiState.Content && it.model.hasUnsavedWeightChanges
      }
    assertIs<SettingsUiState.Content>(draftState)
    val draftLoc = draftState.model.draftScoringWeights.location
    assertEquals(true, draftLoc.override)
    assertEquals(10, draftLoc.maxPenalty)
    assertTrue("denver" in draftLoc.tiers.tier1)
    assertTrue("denver" !in draftLoc.tiers.tier2)
    assertTrue("raleigh" in draftLoc.regions.progressiveIslands)

    viewModel.onIntent(SettingsUiIntent.SaveScoringWeights)
    testDispatcher.scheduler.advanceUntilIdle()

    val savedState =
      viewModel.uiState.first {
        it is SettingsUiState.Content && it.model.weightsSavedBanner && !it.model.hasUnsavedWeightChanges
      }
    assertIs<SettingsUiState.Content>(savedState)
    assertEquals(true, persistedFlow.value.location.override)

    viewModel.onIntent(SettingsUiIntent.ResetScoringWeights)
    testDispatcher.scheduler.advanceUntilIdle()

    assertEquals(ScoringWeights.DEFAULT, persistedFlow.value)
  }

  @Test
  public fun `change app icon updates persisted settings and ui model`(): Unit = runTest {
    val repo = FakeSettingsRepository()
    val viewModel = createViewModel(repo = repo)

    viewModel.onIntent(SettingsUiIntent.ChangeAppIcon(AppIconVariant.PRIDE_RAINBOW_LETTERS))
    testDispatcher.scheduler.advanceUntilIdle()

    assertEquals(AppIconVariant.PRIDE_RAINBOW_LETTERS, repo.settings.value.appIconVariant)
    val state = viewModel.uiState.first {
      it is SettingsUiState.Content &&
        it.model.appIconVariant == AppIconVariant.PRIDE_RAINBOW_LETTERS
    }
    assertIs<SettingsUiState.Content>(state)
  }
}
