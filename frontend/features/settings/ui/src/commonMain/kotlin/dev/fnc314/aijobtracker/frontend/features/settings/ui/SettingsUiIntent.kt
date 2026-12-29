package dev.fnc314.aijobtracker.frontend.features.settings.ui

import androidx.compose.runtime.Immutable
import dev.fnc314.aijobtracker.frontend.core.data.model.DeviceRegistrationStatus
import dev.fnc314.aijobtracker.frontend.core.data.model.ScoringWeights
import dev.fnc314.aijobtracker.frontend.core.data.platform.PlatformCapabilities
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppIconVariant
import dev.fnc314.aijobtracker.frontend.core.data.settings.UiMode
import dev.fnc314.aijobtracker.frontend.core.navigation.NavBackStackBehavior

/**
 * Editable destination and state bucket categories inside [ScoringWeights.location].
 */
public enum class LocationDestinationBucket {
  /** Tier 1 highest preference destinations (`remote`, `pittsburgh`, etc.). */
  TIER_1,

  /** Tier 2 major hubs including Silicon Valley / Bay Area & Greater LA corridors. */
  TIER_2,

  /** Tier 3 moderate positive progressive/major metros. */
  TIER_3,

  /** Progressive/LGBTQ+-friendly cities shielded from conservative state penalties. */
  PROGRESSIVE_ISLANDS,

  /** Two-letter state codes receiving moderate conservative penalty. */
  MODERATE_CONSERVATIVE_STATES,

  /** Two-letter state codes receiving strong conservative penalty. */
  STRONG_CONSERVATIVE_STATES,
}

/**
 * User-initiated intents dispatched to [SettingsViewModel].
 */
public sealed interface SettingsUiIntent {
  /** Changes the active theme mode ([UiMode]). */
  public data class ChangeUiMode(public val uiMode: UiMode) : SettingsUiIntent

  /** Changes the top-level navigation back-stack behavior ([NavBackStackBehavior]). */
  public data class ChangeNavBackStackBehavior(public val behavior: NavBackStackBehavior) : SettingsUiIntent

  /** Sets the primary Material 3 seed palette color hex code. */
  public data class ChangeSeedColor(public val hex: String) : SettingsUiIntent

  /** Changes the active application launcher/window/tab icon ([AppIconVariant]). */
  public data class ChangeAppIcon(public val variant: AppIconVariant) : SettingsUiIntent

  /** Requests user sign out. */
  public data object ClickSignOut : SettingsUiIntent

  /** Requests back navigation to the preceding screen. */
  public data object ClickBack : SettingsUiIntent

  /** Toggles the multiplatform diagnostic inspector overlay. */
  public data class ToggleKmpInspector(public val enabled: Boolean) : SettingsUiIntent

  /** Toggles the in-app Markdown/text viewer (mobile only). */
  public data class ToggleInAppTextViewer(public val enabled: Boolean) : SettingsUiIntent

  /**
   * Enables or disables periodic background cache refreshes.
   *
   * @property enabled Whether automatic background synchronization should run.
   */
  public data class ToggleBackgroundSync(public val enabled: Boolean) : SettingsUiIntent

  /**
   * Changes the interval used for periodic background cache refreshes.
   *
   * @property intervalMinutes Requested refresh interval in minutes; unsupported values are ignored.
   */
  public data class ChangeBackgroundSyncInterval(public val intervalMinutes: Int) : SettingsUiIntent

  /** Deregisters the active device from receiving push notifications. */
  public data object DeregisterNotifications : SettingsUiIntent

  /** Registers or updates the active device to receive push notifications. */
  public data object RegisterNotifications : SettingsUiIntent

  /** User denied system notification permission request. */
  public data object NotificationPermissionDenied : SettingsUiIntent

  /** Updates keyword dimension weights inside draft [ScoringWeights]. */
  public data class UpdateDimensionWeights(
    public val technical: Double,
    public val experience: Double,
    public val behavioral: Double,
    public val career: Double,
  ) : SettingsUiIntent

  /** Normalizes draft dimension weights proportionally so they sum cleanly to `1.0`. */
  public data object AutoBalanceDimensionWeights : SettingsUiIntent

  /** Updates role-level, sector, and location scaling multipliers. */
  public data class UpdateMultipliers(
    public val roleLevel: Double,
    public val sector: Double,
    public val location: Double,
  ) : SettingsUiIntent

  /** Toggles the global 0% location override flag. */
  public data class ToggleLocationOverride(public val enabled: Boolean) : SettingsUiIntent

  /** Updates the clamped `0..15` max location penalty cap. */
  public data class UpdateMaxLocationPenalty(public val maxPenalty: Int) : SettingsUiIntent

  /** Updates location tier bonus values. */
  public data class UpdateLocationBonuses(
    public val tier1: Int,
    public val tier2: Int,
    public val tier3: Int,
  ) : SettingsUiIntent

  /** Updates conservative state penalties, small-city high-CoL penalty, and hybrid factor. */
  public data class UpdateLocationPenalties(
    public val moderateConservative: Int,
    public val strongConservative: Int,
    public val smallCityHighCol: Int,
    public val hybridPenaltyFactor: Double,
  ) : SettingsUiIntent

  /** Adds a destination city or state token to [bucket]. */
  public data class AddDestinationToTier(
    public val bucket: LocationDestinationBucket,
    public val destination: String,
  ) : SettingsUiIntent

  /** Removes a destination city or state token from [bucket]. */
  public data class RemoveDestinationFromTier(
    public val bucket: LocationDestinationBucket,
    public val destination: String,
  ) : SettingsUiIntent

  /** Moves [destination] from [from] bucket to [to] bucket. */
  public data class MoveDestinationTier(
    public val from: LocationDestinationBucket,
    public val to: LocationDestinationBucket,
    public val destination: String,
  ) : SettingsUiIntent

  /** Persists draft scoring weights to Firestore `meta/scoring-weights`. */
  public data object SaveScoringWeights : SettingsUiIntent

  /** Resets scoring weights back to [ScoringWeights.DEFAULT]. */
  public data object ResetScoringWeights : SettingsUiIntent

  /** Clears transient scoring-weights error or saved feedback banners. */
  public data object DismissWeightsFeedback : SettingsUiIntent
}

/**
 * Presentation state representing device push notification status, bridging canonical
 * [DeviceRegistrationStatus] with in-flight UI operation feedback.
 */
public sealed interface DeviceNotificationUiState {
  /**
   * Canonical state synced with backend/Firestore.
   */
  public data class Settled(public val status: DeviceRegistrationStatus) : DeviceNotificationUiState

  /** In-flight registration operation. */
  public data object Registering : DeviceNotificationUiState

  /** In-flight deregistration operation. */
  public data object Deregistering : DeviceNotificationUiState

  /** Permission denied by user. */
  public data object PermissionDenied : DeviceNotificationUiState

  /** Registration or deregistration operation failed. */
  public data class Failed(public val error: String? = null) : DeviceNotificationUiState
}

/**
 * Presentation model capturing user-configurable application and ranking preferences.
 *
 * @property uiMode Active theme mode ([UiMode]).
 * @property seedColorHex Primary brand seed color formatted as `#RRGGBB`.
 * @property isSystemDark Whether dark theme appearance is currently active.
 * @property randomSeedSuggestions Curated preset seed color hex strings for quick selection.
 * @property kmpInspectorEnabled Whether the developer KMP inspector overlay is active.
 * @property backgroundSyncEnabled Whether periodic background cache refresh is enabled.
 * @property backgroundSyncIntervalMinutes Interval in minutes between background cache refreshes.
 * @property navBackStackBehavior Strategy controlling top-level destination back-stack behavior.
 * @property showInAppTextViewerSetting Whether platform supports toggling the in-app viewer.
 * @property inAppTextViewerEnabled Whether documents render inside the app instead of externally.
 * @property supportsPushNotifications Whether platform supports push notifications.
 * @property notificationStatus Active push notification registration status.
 * @property scoringWeights Last persisted/active [ScoringWeights] from repository.
 * @property draftScoringWeights Editable in-progress [ScoringWeights] displayed by controls.
 * @property hasUnsavedWeightChanges True when [draftScoringWeights] differs from [scoringWeights].
 * @property isSavingWeights True while a save or reset call is in flight.
 * @property weightsErrorMessage Validation or network error message for scoring weights, if any.
 * @property weightsSavedBanner True briefly after a successful weights save/reset.
 */
@Immutable
public data class SettingsUiModel(
  public val uiMode: UiMode,
  public val seedColorHex: String,
  public val isSystemDark: Boolean,
  public val randomSeedSuggestions: List<String>,
  public val appIconVariant: AppIconVariant = AppIconVariant.ORIGINAL,
  public val supportsAppIconSwitching: Boolean = PlatformCapabilities.supportsAppIconSwitching,
  public val kmpInspectorEnabled: Boolean,
  public val backgroundSyncEnabled: Boolean,
  public val backgroundSyncIntervalMinutes: Int,
  public val navBackStackBehavior: NavBackStackBehavior = NavBackStackBehavior.DEDUPLICATE,
  public val showInAppTextViewerSetting: Boolean = PlatformCapabilities.supportsInAppTextViewerToggle,
  public val inAppTextViewerEnabled: Boolean = false,
  public val supportsPushNotifications: Boolean = PlatformCapabilities.supportsPushNotifications,
  public val notificationStatus: DeviceNotificationUiState =
    DeviceNotificationUiState.Settled(
      DeviceRegistrationStatus.DEVICE_REGISTRATION_STATUS_UNSPECIFIED,
    ),
  public val scoringWeights: ScoringWeights = ScoringWeights.DEFAULT,
  public val draftScoringWeights: ScoringWeights = ScoringWeights.DEFAULT,
  public val hasUnsavedWeightChanges: Boolean = false,
  public val isSavingWeights: Boolean = false,
  public val weightsErrorMessage: String? = null,
  public val weightsSavedBanner: Boolean = false,
)
