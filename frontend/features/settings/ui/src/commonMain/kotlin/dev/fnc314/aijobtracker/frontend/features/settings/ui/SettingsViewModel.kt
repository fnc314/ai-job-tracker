package dev.fnc314.aijobtracker.frontend.features.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.fnc314.aijobtracker.frontend.core.data.model.DeviceRegistrationStatus
import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringWeights
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppIconVariant
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettings
import dev.fnc314.aijobtracker.frontend.core.data.settings.UiMode
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.DeregisterDeviceNotificationsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.ObserveScoringWeightsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.ObserveSettingsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.RefreshScoringWeightsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.RegisterDeviceNotificationsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.ResetScoringWeightsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.UpdateScoringWeightsUseCase
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.UpdateSettingsUseCase
import dev.fnc314.aijobtracker.frontend.features.signin.domain.usecase.SignOutUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Transient UI state tracking unsaved scoring-weight edits, save progress, and feedback. */
private data class ScoringDraftStatus(
  /** Unsaved scoring weights draft, or `null` when synced with persisted weights. */
  internal val draft: ScoringWeights? = null,
  /** Whether a scoring weights save or reset request is currently running. */
  internal val isSaving: Boolean = false,
  /** Latest error message from saving or resetting scoring weights, if any. */
  internal val error: String? = null,
  /** Whether the post-save confirmation banner should be displayed. */
  internal val savedBanner: Boolean = false,
)

private const val STOP_TIMEOUT_MILLIS = 5000L

/**
 * Presentation ViewModel managing appearance and background synchronization preferences,
 * dynamic scoring weights, notification registration, and session sign-out.
 */
public class SettingsViewModel(
  private val observeSettingsUseCase: ObserveSettingsUseCase,
  private val updateSettingsUseCase: UpdateSettingsUseCase,
  private val signOutUseCase: SignOutUseCase,
  private val deregisterDeviceNotificationsUseCase: DeregisterDeviceNotificationsUseCase,
  private val registerDeviceNotificationsUseCase: RegisterDeviceNotificationsUseCase,
  private val observeScoringWeightsUseCase: ObserveScoringWeightsUseCase,
  private val updateScoringWeightsUseCase: UpdateScoringWeightsUseCase,
  private val resetScoringWeightsUseCase: ResetScoringWeightsUseCase,
  private val refreshScoringWeightsUseCase: RefreshScoringWeightsUseCase,
) : ViewModel() {
  private val draftDelegate = ScoringWeightsDraftDelegate()
  private val isNavigatingBack: MutableStateFlow<Boolean> = MutableStateFlow(false)
  private val isSigningOut: MutableStateFlow<Boolean> = MutableStateFlow(false)
  private val notificationStatus: MutableStateFlow<DeviceNotificationUiState> =
    MutableStateFlow(
      DeviceNotificationUiState.Settled(DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_UNSPECIFIED),
    )
  private val scoringDraftStatus: MutableStateFlow<ScoringDraftStatus> = MutableStateFlow(ScoringDraftStatus())

  private val seedSuggestions: List<String> =
    listOf(
      "#2F5597", // Professional Blue
      "#1B5E20", // Emerald
      "#3F51B5", // Indigo
      "#FF8F00", // Amber
      "#00838F", // Teal
      "#B71C1C", // Crimson
    )

  init {
    viewModelScope.launch {
      refreshScoringWeightsUseCase()
    }
  }

  /**
   * Observable stream of [SettingsUiState] emitting the current UI theme, scoring weights,
   * notification controls, and navigation triggers.
   */
  public val uiState: StateFlow<SettingsUiState> =
    combine(
      observeSettingsUseCase(),
      isNavigatingBack,
      isSigningOut,
      notificationStatus,
      combine(observeScoringWeightsUseCase(), scoringDraftStatus) { persisted, draftStatus ->
        persisted to draftStatus
      },
    ) {
        settings: AppSettings,
        isNavigatingBack: Boolean,
        isSigningOut: Boolean,
        notificationStatus: DeviceNotificationUiState,
        (persistedWeights, draftStatus),
      ->
      when {
        isNavigatingBack -> {
          SettingsUiState.NavigateBack
        }

        isSigningOut -> {
          SettingsUiState.NavigateToSignIn
        }

        else -> {
          val activeDraft = draftStatus.draft ?: persistedWeights
          val hasUnsaved = activeDraft != persistedWeights
          val validationError = activeDraft.validate().firstOrNull()
          SettingsUiState.Content(
            model =
            SettingsUiModel(
              uiMode = settings.uiMode,
              seedColorHex = settings.seedColorHex,
              isSystemDark = settings.uiMode == UiMode.DARK,
              randomSeedSuggestions = seedSuggestions,
              appIconVariant = settings.appIconVariant,
              kmpInspectorEnabled = settings.enableKmpInspector,
              backgroundSyncEnabled = settings.backgroundSyncEnabled,
              backgroundSyncIntervalMinutes = settings.backgroundSyncIntervalMinutes,
              navBackStackBehavior = settings.navBackStackBehavior,
              inAppTextViewerEnabled = settings.renderMarkdownInternally,
              notificationStatus = notificationStatus,
              scoringWeights = persistedWeights,
              draftScoringWeights = activeDraft,
              hasUnsavedWeightChanges = hasUnsaved,
              isSavingWeights = draftStatus.isSaving,
              weightsErrorMessage = draftStatus.error ?: validationError,
              weightsSavedBanner = draftStatus.savedBanner,
            ),
          )
        }
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = SettingsUiState.Loading,
    )

  /**
   * Dispatches a user intent to be processed by this ViewModel.
   *
   * @param intent The [SettingsUiIntent] to process.
   */
  public fun onIntent(intent: SettingsUiIntent) {
    val updatedDraft = draftDelegate.applyDraftIntent(currentDraft(), intent)
    if (updatedDraft != null) {
      scoringDraftStatus.value =
        scoringDraftStatus.value.copy(
          draft = updatedDraft,
          error = null,
          savedBanner = false,
        )
      return
    }

    if (handleBackgroundSyncIntent(intent)) {
      return
    }

    when (intent) {
      is SettingsUiIntent.ChangeUiMode -> {
        updateSettings { it.copy(uiMode = intent.uiMode) }
      }

      is SettingsUiIntent.ChangeSeedColor -> {
        handleChangeSeedColor(intent.hex)
      }

      is SettingsUiIntent.ChangeAppIcon -> {
        handleChangeAppIcon(intent.variant)
      }

      is SettingsUiIntent.ToggleKmpInspector -> {
        updateSettings { it.copy(enableKmpInspector = intent.enabled) }
      }

      is SettingsUiIntent.ToggleInAppTextViewer -> {
        handleToggleInAppTextViewer(intent.enabled)
      }

      SettingsUiIntent.DeregisterNotifications,
      SettingsUiIntent.RegisterNotifications,
      SettingsUiIntent.NotificationPermissionDenied,
      -> {
        handleNotificationIntent(intent)
      }

      SettingsUiIntent.ClickSignOut -> {
        handleSignOut()
      }

      SettingsUiIntent.ClickBack -> {
        isNavigatingBack.value = true
      }

      SettingsUiIntent.SaveScoringWeights -> {
        handleSaveScoringWeights()
      }

      SettingsUiIntent.ResetScoringWeights -> {
        submitScoringWeights("Failed to reset scoring weights") {
          resetScoringWeightsUseCase()
        }
      }

      SettingsUiIntent.DismissWeightsFeedback -> {
        scoringDraftStatus.value = scoringDraftStatus.value.copy(error = null, savedBanner = false)
      }

      else -> {}
    }
  }

  private fun handleBackgroundSyncIntent(intent: SettingsUiIntent): Boolean = when (intent) {
    is SettingsUiIntent.ChangeNavBackStackBehavior -> {
      updateSettings {
        it.copy(
          navBackStackBehavior = intent.behavior,
          userOverriddenKeys = it.userOverriddenKeys + AppSettings.KEY_NAV_BACK_STACK_BEHAVIOR,
        )
      }
      true
    }

    is SettingsUiIntent.ToggleBackgroundSync -> {
      updateSettings { it.copy(backgroundSyncEnabled = intent.enabled) }
      true
    }

    is SettingsUiIntent.ChangeBackgroundSyncInterval -> {
      if (intent.intervalMinutes in AppSettings.SUPPORTED_SYNC_INTERVAL_MINUTES) {
        updateSettings { it.copy(backgroundSyncIntervalMinutes = intent.intervalMinutes) }
      }
      true
    }

    else -> {
      false
    }
  }

  private fun handleNotificationIntent(intent: SettingsUiIntent) {
    when (intent) {
      SettingsUiIntent.DeregisterNotifications -> {
        updateNotificationRegistration(
          pendingState = DeviceNotificationUiState.Deregistering,
          settledStatus = DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_DEREGISTERED,
          failureMessage = "Deregistration failed",
        ) { deregisterDeviceNotificationsUseCase() }
      }

      SettingsUiIntent.RegisterNotifications -> {
        updateNotificationRegistration(
          pendingState = DeviceNotificationUiState.Registering,
          settledStatus = DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_ACTIVE,
          failureMessage = "Registration failed",
        ) { registerDeviceNotificationsUseCase() }
      }

      SettingsUiIntent.NotificationPermissionDenied -> {
        notificationStatus.value = DeviceNotificationUiState.PermissionDenied
      }

      else -> {}
    }
  }

  private fun currentDraft(): ScoringWeights = scoringDraftStatus.value.draft ?: observeScoringWeightsUseCase().value

  private fun handleSaveScoringWeights() {
    val draft = currentDraft()
    val errors = draft.validate()
    if (errors.isNotEmpty()) {
      scoringDraftStatus.value = scoringDraftStatus.value.copy(error = errors.first())
      return
    }
    submitScoringWeights("Failed to save scoring weights") {
      updateScoringWeightsUseCase(draft)
    }
  }

  private fun submitScoringWeights(fallbackError: String, action: suspend () -> Result<ScoringWeights>) {
    viewModelScope.launch {
      scoringDraftStatus.value = scoringDraftStatus.value.copy(isSaving = true, error = null)
      val result = action()
      scoringDraftStatus.value =
        if (result.isSuccess) {
          ScoringDraftStatus(
            draft = null,
            isSaving = false,
            error = null,
            savedBanner = true,
          )
        } else {
          scoringDraftStatus.value.copy(
            isSaving = false,
            error = result.exceptionOrNull()?.message ?: fallbackError,
            savedBanner = false,
          )
        }
    }
  }

  private fun updateSettings(transform: (AppSettings) -> AppSettings) {
    val currentSettings: AppSettings = observeSettingsUseCase().value
    updateSettingsUseCase(transform(currentSettings))
  }

  private fun handleToggleInAppTextViewer(enabled: Boolean) {
    updateSettings {
      it.copy(
        enableInAppTextViewer = enabled,
        renderMarkdownInternally = enabled,
      )
    }
  }

  private fun handleChangeAppIcon(variant: AppIconVariant) {
    updateSettings {
      it.copy(
        appIconVariant = variant,
        userOverriddenKeys = it.userOverriddenKeys + AppSettings.KEY_APP_ICON_VARIANT,
      )
    }
    AppIconSwitcher.applyIcon(variant)
  }

  private fun handleChangeSeedColor(hex: String) {
    // Defense-in-depth: accept both #RRGGBB and RRGGBB, normalize to #RRGGBB
    val normalized = hex.removePrefix("#")
    if (normalized.length == HEX_COLOR_LENGTH && normalized.matches(HEX_COLOR_REGEX)) {
      updateSettings {
        it.copy(
          seedColorHex = "#$normalized",
          userOverriddenKeys = it.userOverriddenKeys + AppSettings.KEY_THEME_SEED_COLOR_HEX,
        )
      }
    }
  }

  private fun updateNotificationRegistration(
    pendingState: DeviceNotificationUiState,
    settledStatus: DeviceRegistrationStatus,
    failureMessage: String,
    action: suspend () -> Boolean,
  ) {
    viewModelScope.launch {
      notificationStatus.value = pendingState
      val success = action()
      notificationStatus.value =
        if (success) {
          DeviceNotificationUiState.Settled(settledStatus)
        } else {
          DeviceNotificationUiState.Failed(failureMessage)
        }
    }
  }

  private fun handleSignOut() {
    viewModelScope.launch {
      signOutUseCase()
      isSigningOut.value = true
    }
  }

  private companion object {
    private const val HEX_COLOR_LENGTH: Int = 6
    private val HEX_COLOR_REGEX: Regex = Regex("[0-9a-fA-F]{6}")
  }
}
