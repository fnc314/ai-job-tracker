package dev.fnc314.aijobtracker.frontend.app.core.di

import dev.fnc314.aijobtracker.frontend.app.core.sync.WebBackgroundSyncScheduler
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncScheduler
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/**
 * Web JS Koin module registering [WebBackgroundSyncScheduler].
 *
 * @return Web JS sync Koin [Module].
 */
public actual fun platformSyncModule(): Module = module {
  single<WebBackgroundSyncScheduler>() bind BackgroundSyncScheduler::class
}
