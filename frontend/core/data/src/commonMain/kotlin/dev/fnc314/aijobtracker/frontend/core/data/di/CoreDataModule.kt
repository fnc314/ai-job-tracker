package dev.fnc314.aijobtracker.frontend.core.data.di

import dev.fnc314.aijobtracker.frontend.core.data.cache.CacheFreshnessTracker
import dev.fnc314.aijobtracker.frontend.core.data.database.DatabaseHolder
import dev.fnc314.aijobtracker.frontend.core.data.database.createLocalDatabase
import dev.fnc314.aijobtracker.frontend.core.data.json.globalJson
import dev.fnc314.aijobtracker.frontend.core.data.platform.PlatformDeviceInfoProvider
import dev.fnc314.aijobtracker.frontend.core.data.platform.PlatformFileOpener
import dev.fnc314.aijobtracker.frontend.core.data.platform.PlatformPushTokenProvider
import dev.fnc314.aijobtracker.frontend.core.data.platform.createPlatformDeviceInfoProvider
import dev.fnc314.aijobtracker.frontend.core.data.platform.createPlatformPushTokenProvider
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettingsRepository
import dev.fnc314.aijobtracker.frontend.core.data.settings.SettingsStorage
import dev.fnc314.aijobtracker.frontend.core.data.settings.createSettingsStorage
import dev.fnc314.aijobtracker.frontend.core.data.source.LocalDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.NetworkDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.NotificationRemoteDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.RemoteDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.createRemoteDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.impl.LocalDataSourceImpl
import dev.fnc314.aijobtracker.frontend.core.data.source.impl.NetworkDataSourceImpl
import dev.fnc314.aijobtracker.frontend.core.data.source.impl.NotificationRemoteDataSourceImpl
import kotlinx.serialization.json.Json
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single
import kotlin.time.Clock

/**
 * Koin dependency injection module providing foundational core data singletons.
 *
 * Registers:
 * - [Json] ([globalJson])
 * - [SettingsStorage] ([createSettingsStorage])
 * - [AppSettingsRepository] ([AppSettingsRepository])
 * - [PlatformFileOpener]
 * - [DatabaseHolder] ([createLocalDatabase])
 * - [LocalDataSource] ([LocalDataSourceImpl])
 * - [NetworkDataSource] ([NetworkDataSourceImpl])
 */
public val coreDataModule: Module = module {
  single<Clock> { Clock.System }
  single<Json> { globalJson }
  single<SettingsStorage> { createSettingsStorage() }
  single<AppSettingsRepository>()
  single<CacheFreshnessTracker>()
  single<PlatformFileOpener>()
  single { DatabaseHolder(createLocalDatabase()) }
  single<LocalDataSourceImpl>() bind LocalDataSource::class
  single<NetworkDataSourceImpl>() bind NetworkDataSource::class
  single<NotificationRemoteDataSourceImpl>() bind NotificationRemoteDataSource::class
  single<PlatformDeviceInfoProvider> { createPlatformDeviceInfoProvider() }
  single<PlatformPushTokenProvider> { createPlatformPushTokenProvider() }
  single<RemoteDataSource> { createRemoteDataSource() }
}
