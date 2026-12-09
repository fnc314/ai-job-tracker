package dev.fnc314.aijobtracker.frontend.core.data.sync

private const val WEB_DEFAULT_SYNC_INTERVAL_MINUTES = 15

/**
 * Web WasmJS default background sync interval (`15` minutes) while the browser tab is visible.
 *
 * @return Default background sync interval in minutes.
 */
public actual fun defaultBackgroundSyncIntervalMinutes(): Int = WEB_DEFAULT_SYNC_INTERVAL_MINUTES
