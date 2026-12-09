package dev.fnc314.aijobtracker.frontend.core.data.sync

private const val MOBILE_DEFAULT_SYNC_INTERVAL_MINUTES = 30

/**
 * iOS default background sync interval (`30` minutes) aligned with `BGAppRefreshTask` scheduling.
 *
 * @return Default background sync interval in minutes.
 */
public actual fun defaultBackgroundSyncIntervalMinutes(): Int = MOBILE_DEFAULT_SYNC_INTERVAL_MINUTES
