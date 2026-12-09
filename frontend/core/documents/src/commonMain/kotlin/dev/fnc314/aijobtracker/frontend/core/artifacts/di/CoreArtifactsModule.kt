package dev.fnc314.aijobtracker.frontend.core.artifacts.di

import dev.fnc314.aijobtracker.frontend.core.artifacts.impl.ArtifactsRepositoryImpl
import dev.fnc314.aijobtracker.frontend.core.artifacts.model.ArtifactsRepository
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/**
 * Koin module declaring the core artifacts repository binding.
 */
public val coreArtifactsModule: Module = module {
  single<ArtifactsRepositoryImpl>() bind ArtifactsRepository::class
}
