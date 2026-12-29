package dev.fnc314.aijobtracker.frontend.core.remoteconfig.di

import dev.fnc314.aijobtracker.frontend.core.remoteconfig.RemoteConfigRepository
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Platform-specific Koin module binding [dev.fnc314.aijobtracker.frontend.core.remoteconfig.RemoteConfigProvider].
 */
public expect fun platformRemoteConfigModule(): Module

/**
 * Core Koin module providing [RemoteConfigRepository] and platform [dev.fnc314.aijobtracker.frontend.core.remoteconfig.RemoteConfigProvider].
 */
public val coreRemoteConfigModule: Module = module {
  includes(platformRemoteConfigModule())
  single { RemoteConfigRepository(provider = get()) }
}
