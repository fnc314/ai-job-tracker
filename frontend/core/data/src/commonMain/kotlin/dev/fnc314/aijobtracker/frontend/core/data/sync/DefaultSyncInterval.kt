package dev.fnc314.aijobtracker.frontend.core.data.sync

/**
 * Returns the platform-appropriate default background sync interval in minutes.
 *
 * Mobile platforms (`android`, `ios`) default to `30` minutes to balance freshness with battery life;
 * desktop (`jvm`) and web (`js`, `wasmJs`) default to `15` minutes while active.
 *
 * @return Default background sync interval in minutes.
 */
public expect fun defaultBackgroundSyncIntervalMinutes(): Int
