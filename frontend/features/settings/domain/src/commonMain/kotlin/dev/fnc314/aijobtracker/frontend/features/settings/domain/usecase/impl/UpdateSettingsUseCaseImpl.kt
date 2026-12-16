package dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.impl

import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettings
import dev.fnc314.aijobtracker.frontend.features.settings.domain.repository.SettingsRepository
import dev.fnc314.aijobtracker.frontend.features.settings.domain.usecase.UpdateSettingsUseCase

/** Default [UpdateSettingsUseCase] updating application settings via [SettingsRepository]. */
internal class UpdateSettingsUseCaseImpl(private val repository: SettingsRepository) : UpdateSettingsUseCase {
  override operator fun invoke(settings: AppSettings) {
    repository.updateSettings(settings)
  }
}
