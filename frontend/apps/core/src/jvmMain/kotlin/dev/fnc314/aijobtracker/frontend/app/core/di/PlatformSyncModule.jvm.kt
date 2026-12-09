package dev.fnc314.aijobtracker.frontend.app.core.di

import dev.fnc314.aijobtracker.frontend.app.core.sync.DesktopBackgroundSyncScheduler
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncScheduler
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/**
 * Desktop JVM Koin module registering [DesktopBackgroundSyncScheduler].
 *
 * @return Desktop JVM sync Koin [Module].
 */
public actual fun platformSyncModule(): Module = module {
  single<DesktopBackgroundSyncScheduler>() bind BackgroundSyncScheduler::class
}
