package dev.fnc314.aijobtracker.frontend.core.remoteconfig.di

import dev.fnc314.aijobtracker.frontend.core.remoteconfig.RemoteConfigProvider
import dev.fnc314.aijobtracker.frontend.core.remoteconfig.WebRemoteConfigProvider
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Web WasmJS Koin module providing [WebRemoteConfigProvider].
 */
public actual fun platformRemoteConfigModule(): Module = module {
  single<RemoteConfigProvider> { WebRemoteConfigProvider() }
}
