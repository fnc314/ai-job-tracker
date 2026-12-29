package dev.fnc314.aijobtracker.frontend.core.remoteconfig

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Swift-implemented bridge for Apple's `FirebaseRemoteConfig` SDK on iOS.
 *
 * Registered from Swift (`iOSApp.swift`) via [IosRemoteConfigBridgeRegistry.register].
 */
public interface IosRemoteConfigBridge {
  /**
   * Fetches and activates Remote Config values asynchronously, invoking [onComplete] with `true` if activated.
   */
  public fun fetchAndActivate(onComplete: (Boolean) -> Unit)

  /**
   * Returns the string value for [key], or `null` if unset.
   */
  public fun getString(key: String): String?
}

/**
 * Registry holding the Swift-supplied [IosRemoteConfigBridge] implementation.
 */
public object IosRemoteConfigBridgeRegistry {
  private var bridge: IosRemoteConfigBridge? = null
  private val updates = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

  /**
   * Registers the Swift [IosRemoteConfigBridge] instance during iOS app startup.
   */
  public fun register(bridge: IosRemoteConfigBridge) {
    this.bridge = bridge
  }

  /**
   * Notifies Kotlin observers that a real-time Remote Config update was activated on iOS.
   */
  public fun notifyUpdated() {
    updates.tryEmit(Unit)
  }

  /** Returns the currently registered [IosRemoteConfigBridge], if any. */
  internal fun current(): IosRemoteConfigBridge? = bridge

  /** Returns the shared [Flow] of Remote Config update notifications. */
  internal fun updateFlow(): Flow<Unit> = updates.asSharedFlow()
}

/**
 * iOS [RemoteConfigProvider] delegating to [IosRemoteConfigBridgeRegistry].
 */
internal class IosRemoteConfigProvider : RemoteConfigProvider {
  override suspend fun fetchAndActivate(): Boolean = suspendCancellableCoroutine { cont ->
    val bridge = IosRemoteConfigBridgeRegistry.current()
    if (bridge == null) {
      cont.resumeWith(Result.success(false))
      return@suspendCancellableCoroutine
    }
    bridge.fetchAndActivate { activated ->
      if (cont.isActive) {
        cont.resumeWith(Result.success(activated))
      }
    }
  }

  override fun getString(key: String): String? =
    IosRemoteConfigBridgeRegistry.current()?.getString(key)?.takeIf { it.isNotEmpty() }

  override fun observeUpdates(): Flow<Unit> = IosRemoteConfigBridgeRegistry.updateFlow()
}
