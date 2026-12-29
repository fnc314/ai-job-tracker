package dev.fnc314.aijobtracker.frontend.core.remoteconfig.di

import dev.fnc314.aijobtracker.frontend.core.remoteconfig.AndroidRemoteConfigProvider
import dev.fnc314.aijobtracker.frontend.core.remoteconfig.RemoteConfigProvider
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Android Koin module providing [AndroidRemoteConfigProvider].
 */
public actual fun platformRemoteConfigModule(): Module = module {
  single<RemoteConfigProvider> { AndroidRemoteConfigProvider() }
}
