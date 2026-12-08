package dev.fnc314.aijobtracker.frontend.features.scraperesult.ui

import androidx.navigation3.runtime.EntryProviderScope
import dev.fnc314.aijobtracker.frontend.core.navigation.FeatureEntryRegistry
import dev.fnc314.aijobtracker.frontend.core.navigation.JobApplicationsTrackerNavKey
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalAppNavigator
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarRegistrar
import dev.fnc314.aijobtracker.frontend.core.navigation.ToolbarRegistry
import dev.fnc314.aijobtracker.frontend.core.navigation.TopBarActions
import dev.fnc314.aijobtracker.frontend.features_scrape_result_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_scrape_result_ui.generated.resources.scrape_result_title
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.jetbrains.compose.resources.StringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import androidx.navigation3.runtime.NavKey as PlatformNavKey

/**
 * Investigation destination for one scraped posting.
 *
 * @property postingId Stable posting identifier used to hydrate the investigation details.
 */
@Serializable
public data class ScrapeResultRoute(public val postingId: String) : JobApplicationsTrackerNavKey {
  /** Localized title displayed by the application scaffold. */
  @Transient
  override val titleRes: StringResource = Res.string.scrape_result_title

  /** Toolbar configuration for the posting investigation destination. */
  @Transient
  override val topBarActions: TopBarActions = TopBarActions.Detail
}

/** Registers the scraped-posting investigation route. */
public class ScrapeResultEntryRegistry :
  FeatureEntryRegistry,
  ToolbarRegistrar {
  /** Registers scrape-result toolbar configuration into [registry]. */
  override fun invoke(registry: ToolbarRegistry) {
    registry.registerRoute(ScrapeResultRoute::class)
  }

  /** Adds the investigation route to the root entry provider. */
  override operator fun invoke(scope: EntryProviderScope<PlatformNavKey>) {
    scope.entry<ScrapeResultRoute> { route ->
      val navigator = LocalAppNavigator.current
      val viewModel = koinViewModel<ScrapeResultViewModel>(parameters = { parametersOf(route.postingId) })
      ScrapeResultScreen(
        state = viewModel.uiState,
        onRank = viewModel::rank,
        onIgnore = viewModel::ignore,
        onApply = { detail ->
          navigator.navigateToApply(
            initialUrl = detail.url,
            initialCompany = detail.employer,
            initialRole = detail.role,
            initialDescription = detail.description,
          )
        },
      )
    }
  }
}
