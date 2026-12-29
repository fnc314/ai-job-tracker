package dev.fnc314.aijobtracker.frontend.core.remoteconfig.di

import dev.fnc314.aijobtracker.frontend.core.remoteconfig.JvmRemoteConfigProvider
import dev.fnc314.aijobtracker.frontend.core.remoteconfig.RemoteConfigProvider
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Desktop JVM Koin module providing [JvmRemoteConfigProvider].
 */
public actual fun platformRemoteConfigModule(): Module = module {
  single<RemoteConfigProvider> {
    JvmRemoteConfigProvider(
      httpClient = get(),
      authTokenProvider = get(),
      settingsStorage = get(),
    )
  }
}
