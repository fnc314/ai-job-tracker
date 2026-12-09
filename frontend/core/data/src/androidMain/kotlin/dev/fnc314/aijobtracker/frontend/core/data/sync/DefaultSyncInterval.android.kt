package dev.fnc314.aijobtracker.frontend.core.data.sync

private const val MOBILE_DEFAULT_SYNC_INTERVAL_MINUTES = 30

/**
 * Android default background sync interval (`30` minutes) balancing WorkManager freshness and battery.
 *
 * @return Default background sync interval in minutes.
 */
public actual fun defaultBackgroundSyncIntervalMinutes(): Int = MOBILE_DEFAULT_SYNC_INTERVAL_MINUTES
