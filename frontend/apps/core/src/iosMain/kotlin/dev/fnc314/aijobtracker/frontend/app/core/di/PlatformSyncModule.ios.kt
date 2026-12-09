package dev.fnc314.aijobtracker.frontend.app.core.di

import dev.fnc314.aijobtracker.frontend.app.core.sync.IosBackgroundSyncScheduler
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncScheduler
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/**
 * iOS Koin module registering [IosBackgroundSyncScheduler] as [BackgroundSyncScheduler].
 *
 * @return iOS background sync Koin [Module].
 */
public actual fun platformSyncModule(): Module = module {
  single<IosBackgroundSyncScheduler>() bind BackgroundSyncScheduler::class
}
