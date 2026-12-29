@file:OptIn(ExperimentalWasmJsInterop::class)

package dev.fnc314.aijobtracker.frontend.core.remoteconfig

import kotlinx.coroutines.await
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.JsBoolean
import kotlin.js.JsString
import kotlin.js.Promise
import kotlin.js.toBoolean

@JsFun("() => window.__aiJobTrackerRemoteConfig ?? null")
private external fun getRemoteConfigBridge(): JsRemoteConfigBridge?

private external interface JsRemoteConfigBridge : JsAny {
  /** Fetches and activates remote config values. */
  public fun fetchAndActivate(): Promise<JsBoolean>

  /** Returns the string value for [key], or `null` if unset. */
  public fun getString(key: String): JsString?
}

/**
 * Web WasmJS [RemoteConfigProvider] delegating to `window.__aiJobTrackerRemoteConfig`.
 */
internal class WebRemoteConfigProvider : RemoteConfigProvider {
  override suspend fun fetchAndActivate(): Boolean = runCatching {
    val bridge = getRemoteConfigBridge() ?: return@runCatching false
    bridge.fetchAndActivate().await<JsBoolean>().toBoolean()
  }.getOrDefault(false)

  override fun getString(key: String): String? = runCatching {
    getRemoteConfigBridge()?.getString(key)?.toString()?.takeIf { it.isNotEmpty() }
  }.getOrNull()
}
