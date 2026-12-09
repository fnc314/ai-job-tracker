package dev.fnc314.aijobtracker.frontend.core.data.sync

private const val DESKTOP_DEFAULT_SYNC_INTERVAL_MINUTES = 15

/**
 * Desktop JVM default background sync interval (`15` minutes) while the application window is running.
 *
 * @return Default background sync interval in minutes.
 */
public actual fun defaultBackgroundSyncIntervalMinutes(): Int = DESKTOP_DEFAULT_SYNC_INTERVAL_MINUTES
