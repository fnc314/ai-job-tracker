package dev.fnc314.aijobtracker.frontend.core.remoteconfig

import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.ConfigUpdate
import com.google.firebase.remoteconfig.ConfigUpdateListener
import com.google.firebase.remoteconfig.FirebaseRemoteConfigException
import com.google.firebase.remoteconfig.remoteConfig
import dev.fnc314.aijobtracker.frontend.core.data.ApplicationContextHolder
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Android [RemoteConfigProvider] backed by the Firebase Android Remote Config SDK.
 */
internal class AndroidRemoteConfigProvider : RemoteConfigProvider {
  private val remoteConfig by lazy {
    Firebase.remoteConfig.apply {
      setDefaultsAsync(
        mapOf(
          RemoteConfigKeys.NAV_BACK_STACK_BEHAVIOR to "DEDUPLICATE",
          RemoteConfigKeys.THEME_SEED_COLOR_HEX to RemoteConfigValues.DEFAULT_THEME_SEED_COLOR_HEX,
          RemoteConfigKeys.APP_ICON_VARIANT to "ORIGINAL",
        ),
      )
    }
  }

  override suspend fun fetchAndActivate(): Boolean = runCatching {
    val app = ApplicationContextHolder.application
      ?: return@runCatching false
    if (FirebaseApp.getApps(app).isEmpty()) {
      return@runCatching false
    }
    remoteConfig.fetchAndActivate().await()
  }.getOrDefault(false)

  override fun getString(key: String): String? = runCatching {
    val app = ApplicationContextHolder.application
      ?: return@runCatching null
    if (FirebaseApp.getApps(app).isEmpty()) {
      return@runCatching null
    }
    remoteConfig.getString(key).takeIf { it.isNotEmpty() }
  }.getOrNull()

  override fun observeUpdates(): Flow<Unit> = callbackFlow {
    val app = ApplicationContextHolder.application
    val registration = runCatching {
      if (app == null || FirebaseApp.getApps(app).isEmpty()) {
        return@runCatching null
      }
      remoteConfig.addOnConfigUpdateListener(
        object : ConfigUpdateListener {
          override fun onUpdate(configUpdate: ConfigUpdate) {
            remoteConfig.activate().addOnCompleteListener {
              trySend(Unit)
            }
          }

          override fun onError(error: FirebaseRemoteConfigException) = Unit
        },
      )
    }.getOrNull()

    awaitClose {
      registration?.remove()
    }
  }
}
