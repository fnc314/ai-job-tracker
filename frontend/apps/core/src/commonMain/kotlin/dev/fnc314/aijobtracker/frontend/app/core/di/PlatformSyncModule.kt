package dev.fnc314.aijobtracker.frontend.app.core.di

import org.koin.core.module.Module

/**
 * Provides target-specific Koin bindings for [dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncScheduler]
 * and any platform workers (such as Android `WorkManager` workers).
 *
 * @return Platform-specific Koin [Module].
 */
public expect fun platformSyncModule(): Module
