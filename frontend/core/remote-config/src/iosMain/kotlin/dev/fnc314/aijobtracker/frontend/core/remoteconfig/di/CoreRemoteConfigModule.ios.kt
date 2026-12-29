package dev.fnc314.aijobtracker.frontend.core.remoteconfig.di

import dev.fnc314.aijobtracker.frontend.core.remoteconfig.IosRemoteConfigProvider
import dev.fnc314.aijobtracker.frontend.core.remoteconfig.RemoteConfigProvider
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * iOS Koin module providing [IosRemoteConfigProvider].
 */
public actual fun platformRemoteConfigModule(): Module = module {
  single<RemoteConfigProvider> { IosRemoteConfigProvider() }
}
