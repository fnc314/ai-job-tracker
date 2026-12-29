package dev.fnc314.aijobtracker.frontend.core.remoteconfig

import kotlinx.coroutines.await
import kotlin.js.Promise

@JsName("Object")
private external interface JsRemoteConfigBridge {
  /** Fetches and activates remote config values. */
  public fun fetchAndActivate(): Promise<Boolean>

  /** Returns the string value for [key], or `null` if unset. */
  public fun getString(key: String): String?
}

private fun getBridge(): JsRemoteConfigBridge? =
  js("window.__aiJobTrackerRemoteConfig").unsafeCast<JsRemoteConfigBridge?>()

/**
 * Web JS [RemoteConfigProvider] delegating to `window.__aiJobTrackerRemoteConfig`.
 */
internal class WebRemoteConfigProvider : RemoteConfigProvider {
  override suspend fun fetchAndActivate(): Boolean = runCatching {
    val bridge = getBridge() ?: return@runCatching false
    bridge.fetchAndActivate().await()
  }.getOrDefault(false)

  override fun getString(key: String): String? = runCatching {
    getBridge()?.getString(key)?.takeIf { it.isNotEmpty() }
  }.getOrNull()
}
