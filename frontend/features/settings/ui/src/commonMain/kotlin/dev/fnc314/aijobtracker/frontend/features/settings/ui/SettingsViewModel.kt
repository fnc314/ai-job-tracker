package dev.fnc314.aijobtracker.frontend.features.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.fnc314.aijobtracker.frontend.core.data.model.BonusMultipliers
import dev.fnc314.aijobtracker.frontend.core.data.model.DeviceRegistrationStatus
import dev.fnc314.aijobtracker.frontend.core.data.model.DimensionWeights
import dev.fnc314.aijobtracker.frontend.core.data.model.LocationBonuses
import dev.fnc314.aijobtracker.frontend.core.data.model.LocationPenalties
import dev.fnc314.aijobtracker.frontend.core.data.model.LocationScoringConfig
import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringWeights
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
import kotlin.math.roundToInt

private data class ScoringDraftStatus(
  val draft: ScoringWeights? = null,
  val isSaving: Boolean = false,
  val error: String? = null,
  val savedBanner: Boolean = false,
)

/**
 * Presentation ViewModel managing user appearance preferences, dynamic scoring weights,
 * notification registration, and session sign-out.
 */
public class SettingsViewModel(
  private val observeSettingsUseCase: ObserveSettingsUseCase,
  private val updateSettingsUseCase: UpdateSettingsUseCase,
  private val signOutUseCase: SignOutUseCase,
  private val deregisterDeviceNotificationsUseCase: DeregisterDeviceNotificationsUseCase,
  private val registerDeviceNotificationsUseCase: RegisterDeviceNotificationsUseCase,
  private val observeScoringWeightsUseCase: ObserveScoringWeightsUseCase =
    ObserveScoringWeightsUseCase {
      MutableStateFlow(ScoringWeights.DEFAULT)
    },
  private val updateScoringWeightsUseCase: UpdateScoringWeightsUseCase =
    UpdateScoringWeightsUseCase {
      Result.success(it)
    },
  private val resetScoringWeightsUseCase: ResetScoringWeightsUseCase =
    ResetScoringWeightsUseCase {
      Result.success(ScoringWeights.DEFAULT)
    },
  private val refreshScoringWeightsUseCase: RefreshScoringWeightsUseCase =
    RefreshScoringWeightsUseCase {
      Result.success(ScoringWeights.DEFAULT)
    },
) : ViewModel() {
  private val _isNavigatingBack: MutableStateFlow<Boolean> = MutableStateFlow(false)
  private val _isSigningOut: MutableStateFlow<Boolean> = MutableStateFlow(false)
  private val _notificationStatus: MutableStateFlow<DeviceNotificationUiState> =
    MutableStateFlow(
      DeviceNotificationUiState.Settled(DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_UNSPECIFIED),
    )
  private val _scoringDraftStatus: MutableStateFlow<ScoringDraftStatus> = MutableStateFlow(ScoringDraftStatus())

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
      _isNavigatingBack,
      _isSigningOut,
      _notificationStatus,
      combine(observeScoringWeightsUseCase(), _scoringDraftStatus) { persisted, draftStatus ->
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
                kmpInspectorEnabled = settings.enableKmpInspector,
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
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = SettingsUiState.Loading,
    )

  /**
   * Dispatches a user intent to be processed by this ViewModel.
   *
   * @param intent The [SettingsUiIntent] to process.
   */
  public fun onIntent(intent: SettingsUiIntent) {
    when (intent) {
      is SettingsUiIntent.ChangeUiMode -> handleChangeUiMode(intent.uiMode)
      is SettingsUiIntent.ChangeSeedColor -> handleChangeSeedColor(intent.hex)
      is SettingsUiIntent.ToggleKmpInspector -> handleKmpInspectorToggle(intent.enabled)
      is SettingsUiIntent.ToggleInAppTextViewer -> handleInAppTextViewerToggle(intent.enabled)
      SettingsUiIntent.DeregisterNotifications -> handleDeregisterNotifications()
      SettingsUiIntent.RegisterNotifications -> handleRegisterNotifications()
      SettingsUiIntent.NotificationPermissionDenied -> handleNotificationPermissionDenied()
      SettingsUiIntent.ClickSignOut -> handleSignOut()
      SettingsUiIntent.ClickBack -> handleClickBack()
      is SettingsUiIntent.UpdateDimensionWeights -> handleUpdateDimensions(intent)
      SettingsUiIntent.AutoBalanceDimensionWeights -> handleAutoBalanceDimensions()
      is SettingsUiIntent.UpdateMultipliers -> handleUpdateMultipliers(intent)
      is SettingsUiIntent.ToggleLocationOverride -> handleToggleLocationOverride(intent.enabled)
      is SettingsUiIntent.UpdateMaxLocationPenalty -> handleUpdateMaxLocationPenalty(intent.maxPenalty)
      is SettingsUiIntent.UpdateLocationBonuses -> handleUpdateLocationBonuses(intent)
      is SettingsUiIntent.UpdateLocationPenalties -> handleUpdateLocationPenalties(intent)
      is SettingsUiIntent.AddDestinationToTier -> handleAddDestination(intent.bucket, intent.destination)
      is SettingsUiIntent.RemoveDestinationFromTier -> handleRemoveDestination(intent.bucket, intent.destination)
      is SettingsUiIntent.MoveDestinationTier -> handleMoveDestination(intent.from, intent.to, intent.destination)
      SettingsUiIntent.SaveScoringWeights -> handleSaveScoringWeights()
      SettingsUiIntent.ResetScoringWeights -> handleResetScoringWeights()
      SettingsUiIntent.DismissWeightsFeedback -> handleDismissWeightsFeedback()
    }
  }

  private fun currentDraft(): ScoringWeights = _scoringDraftStatus.value.draft ?: observeScoringWeightsUseCase().value

  private fun updateDraft(transform: (ScoringWeights) -> ScoringWeights) {
    val updated = transform(currentDraft())
    _scoringDraftStatus.value =
      _scoringDraftStatus.value.copy(
        draft = updated,
        error = null,
        savedBanner = false,
      )
  }

  private fun handleUpdateDimensions(intent: SettingsUiIntent.UpdateDimensionWeights) {
    updateDraft { current ->
      current.copy(
        dimensions =
          DimensionWeights(
            technical = roundTwoDecimals(intent.technical.coerceIn(0.0, 1.0)),
            experience = roundTwoDecimals(intent.experience.coerceIn(0.0, 1.0)),
            behavioral = roundTwoDecimals(intent.behavioral.coerceIn(0.0, 1.0)),
            career = roundTwoDecimals(intent.career.coerceIn(0.0, 1.0)),
          ),
      )
    }
  }

  private fun handleAutoBalanceDimensions() {
    updateDraft { current ->
      val dims = current.dimensions
      val sum = dims.technical + dims.experience + dims.behavioral + dims.career
      val balanced =
        if (sum <= 0.0) {
          DimensionWeights()
        } else {
          val tech = roundTwoDecimals(dims.technical / sum)
          val exp = roundTwoDecimals(dims.experience / sum)
          val behav = roundTwoDecimals(dims.behavioral / sum)
          val career = roundTwoDecimals((1.0 - tech - exp - behav).coerceIn(0.0, 1.0))
          DimensionWeights(technical = tech, experience = exp, behavioral = behav, career = career)
        }
      current.copy(dimensions = balanced)
    }
  }

  private fun handleUpdateMultipliers(intent: SettingsUiIntent.UpdateMultipliers) {
    updateDraft { current ->
      current.copy(
        multipliers =
          BonusMultipliers(
            roleLevel = roundTwoDecimals(intent.roleLevel.coerceIn(0.0, 3.0)),
            sector = roundTwoDecimals(intent.sector.coerceIn(0.0, 3.0)),
            location = roundTwoDecimals(intent.location.coerceIn(0.0, 3.0)),
          ),
      )
    }
  }

  private fun handleToggleLocationOverride(enabled: Boolean) {
    updateDraft { current ->
      current.copy(location = current.location.copy(override = enabled))
    }
  }

  private fun handleUpdateMaxLocationPenalty(maxPenalty: Int) {
    val clamped = maxPenalty.coerceIn(0, LocationScoringConfig.MAX_PENALTY_CAP)
    updateDraft { current ->
      current.copy(location = current.location.copy(maxPenalty = clamped))
    }
  }

  private fun handleUpdateLocationBonuses(intent: SettingsUiIntent.UpdateLocationBonuses) {
    updateDraft { current ->
      current.copy(
        location =
          current.location.copy(
            bonuses =
              LocationBonuses(
                tier1 = intent.tier1.coerceAtLeast(0),
                tier2 = intent.tier2.coerceAtLeast(0),
                tier3 = intent.tier3.coerceAtLeast(0),
              ),
          ),
      )
    }
  }

  private fun handleUpdateLocationPenalties(intent: SettingsUiIntent.UpdateLocationPenalties) {
    updateDraft { current ->
      current.copy(
        location =
          current.location.copy(
            penalties =
              LocationPenalties(
                moderateConservative = intent.moderateConservative.coerceAtMost(0),
                strongConservative = intent.strongConservative.coerceAtMost(0),
                smallCityHighCol = intent.smallCityHighCol.coerceAtMost(0),
              ),
            hybridPenaltyFactor = roundTwoDecimals(intent.hybridPenaltyFactor.coerceIn(0.0, 1.0)),
          ),
      )
    }
  }

  private fun normalizeDestination(
    bucket: LocationDestinationBucket,
    raw: String,
  ): String {
    val trimmed = raw.trim()
    return when (bucket) {
      LocationDestinationBucket.MODERATE_CONSERVATIVE_STATES,
      LocationDestinationBucket.STRONG_CONSERVATIVE_STATES,
      -> trimmed.uppercase()

      else -> trimmed.lowercase()
    }
  }

  private fun mutateBucket(
    weights: ScoringWeights,
    bucket: LocationDestinationBucket,
    transform: (List<String>) -> List<String>,
  ): ScoringWeights {
    val loc = weights.location
    val updatedLocation =
      when (bucket) {
        LocationDestinationBucket.TIER_1 -> {
          loc.copy(tiers = loc.tiers.copy(tier1 = transform(loc.tiers.tier1)))
        }

        LocationDestinationBucket.TIER_2 -> {
          loc.copy(tiers = loc.tiers.copy(tier2 = transform(loc.tiers.tier2)))
        }

        LocationDestinationBucket.TIER_3 -> {
          loc.copy(tiers = loc.tiers.copy(tier3 = transform(loc.tiers.tier3)))
        }

        LocationDestinationBucket.PROGRESSIVE_ISLANDS -> {
          loc.copy(regions = loc.regions.copy(progressiveIslands = transform(loc.regions.progressiveIslands)))
        }

        LocationDestinationBucket.MODERATE_CONSERVATIVE_STATES -> {
          loc.copy(
            regions =
              loc.regions.copy(
                moderateConservativeStates = transform(loc.regions.moderateConservativeStates),
              ),
          )
        }

        LocationDestinationBucket.STRONG_CONSERVATIVE_STATES -> {
          loc.copy(
            regions = loc.regions.copy(strongConservativeStates = transform(loc.regions.strongConservativeStates)),
          )
        }
      }
    return weights.copy(location = updatedLocation)
  }

  private fun handleAddDestination(
    bucket: LocationDestinationBucket,
    rawDestination: String,
  ) {
    val token = normalizeDestination(bucket, rawDestination)
    if (token.isEmpty()) return
    updateDraft { current ->
      mutateBucket(current, bucket) { list ->
        if (list.any { it.equals(token, ignoreCase = true) }) list else list + token
      }
    }
  }

  private fun handleRemoveDestination(
    bucket: LocationDestinationBucket,
    destination: String,
  ) {
    updateDraft { current ->
      mutateBucket(current, bucket) { list ->
        list.filterNot { it.equals(destination, ignoreCase = true) }
      }
    }
  }

  private fun handleMoveDestination(
    from: LocationDestinationBucket,
    to: LocationDestinationBucket,
    destination: String,
  ) {
    if (from == to) return
    val normalizedTarget = normalizeDestination(to, destination)
    if (normalizedTarget.isEmpty()) return
    updateDraft { current ->
      val removed =
        mutateBucket(current, from) { list ->
          list.filterNot { it.equals(destination, ignoreCase = true) }
        }
      mutateBucket(removed, to) { list ->
        if (list.any { it.equals(normalizedTarget, ignoreCase = true) }) list else list + normalizedTarget
      }
    }
  }

  private fun handleSaveScoringWeights() {
    val draft = currentDraft()
    val errors = draft.validate()
    if (errors.isNotEmpty()) {
      _scoringDraftStatus.value = _scoringDraftStatus.value.copy(error = errors.first())
      return
    }
    viewModelScope.launch {
      _scoringDraftStatus.value = _scoringDraftStatus.value.copy(isSaving = true, error = null)
      val result = updateScoringWeightsUseCase(draft)
      _scoringDraftStatus.value =
        if (result.isSuccess) {
          ScoringDraftStatus(
            draft = null,
            isSaving = false,
            error = null,
            savedBanner = true,
          )
        } else {
          _scoringDraftStatus.value.copy(
            isSaving = false,
            error = result.exceptionOrNull()?.message ?: "Failed to save scoring weights",
            savedBanner = false,
          )
        }
    }
  }

  private fun handleResetScoringWeights() {
    viewModelScope.launch {
      _scoringDraftStatus.value = _scoringDraftStatus.value.copy(isSaving = true, error = null)
      val result = resetScoringWeightsUseCase()
      _scoringDraftStatus.value =
        if (result.isSuccess) {
          ScoringDraftStatus(
            draft = null,
            isSaving = false,
            error = null,
            savedBanner = true,
          )
        } else {
          _scoringDraftStatus.value.copy(
            isSaving = false,
            error = result.exceptionOrNull()?.message ?: "Failed to reset scoring weights",
            savedBanner = false,
          )
        }
    }
  }

  private fun handleDismissWeightsFeedback() {
    _scoringDraftStatus.value = _scoringDraftStatus.value.copy(error = null, savedBanner = false)
  }

  private fun roundTwoDecimals(value: Double): Double = (value * 100.0).roundToInt() / 100.0

  private fun handleKmpInspectorToggle(enabled: Boolean) {
    val currentSettings: AppSettings = observeSettingsUseCase().value
    updateSettingsUseCase(currentSettings.copy(enableKmpInspector = enabled))
  }

  private fun handleInAppTextViewerToggle(enabled: Boolean) {
    val currentSettings: AppSettings = observeSettingsUseCase().value
    updateSettingsUseCase(
      currentSettings.copy(
        enableInAppTextViewer = enabled,
        renderMarkdownInternally = enabled,
      ),
    )
  }

  private fun handleChangeUiMode(uiMode: UiMode) {
    val currentSettings: AppSettings = observeSettingsUseCase().value
    updateSettingsUseCase(currentSettings.copy(uiMode = uiMode))
  }

  @Suppress("MagicNumber")
  private fun handleChangeSeedColor(hex: String) {
    // Defense-in-depth: accept both #RRGGBB and RRGGBB, normalize to #RRGGBB
    val normalized = hex.removePrefix("#")
    if (normalized.length == 6 && normalized.matches(Regex("[0-9a-fA-F]{6}"))) {
      val currentSettings: AppSettings = observeSettingsUseCase().value
      updateSettingsUseCase(currentSettings.copy(seedColorHex = "#$normalized"))
    }
  }

  private fun handleDeregisterNotifications() {
    viewModelScope.launch {
      _notificationStatus.value = DeviceNotificationUiState.Deregistering
      val success = deregisterDeviceNotificationsUseCase()
      _notificationStatus.value =
        if (success) {
          DeviceNotificationUiState.Settled(DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_DEREGISTERED)
        } else {
          DeviceNotificationUiState.Failed("Deregistration failed")
        }
    }
  }

  private fun handleRegisterNotifications() {
    viewModelScope.launch {
      _notificationStatus.value = DeviceNotificationUiState.Registering
      val success = registerDeviceNotificationsUseCase()
      _notificationStatus.value =
        if (success) {
          DeviceNotificationUiState.Settled(DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_ACTIVE)
        } else {
          DeviceNotificationUiState.Failed("Registration failed")
        }
    }
  }

  private fun handleNotificationPermissionDenied() {
    _notificationStatus.value = DeviceNotificationUiState.PermissionDenied
  }

  private fun handleSignOut() {
    viewModelScope.launch {
      signOutUseCase()
      _isSigningOut.value = true
    }
  }

  private fun handleClickBack() {
    _isNavigatingBack.value = true
  }
}