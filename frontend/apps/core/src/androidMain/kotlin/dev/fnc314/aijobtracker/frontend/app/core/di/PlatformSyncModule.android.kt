package dev.fnc314.aijobtracker.frontend.app.core.di

import dev.fnc314.aijobtracker.frontend.app.core.sync.AndroidBackgroundSyncScheduler
import dev.fnc314.aijobtracker.frontend.app.core.sync.SyncJobApplicationsWorker
import dev.fnc314.aijobtracker.frontend.core.data.sync.BackgroundSyncScheduler
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.worker

/**
 * Android Koin module registering [SyncJobApplicationsWorker] and [AndroidBackgroundSyncScheduler].
 *
 * @return Android WorkManager Koin [Module].
 */
public actual fun platformSyncModule(): Module = module {
  worker<SyncJobApplicationsWorker>()
  single<AndroidBackgroundSyncScheduler>() bind BackgroundSyncScheduler::class
}
