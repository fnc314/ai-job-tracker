@file:OptIn(ExperimentalMaterial3Api::class)

package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.fnc314.aijobtracker.frontend.core.data.settings.AppSettings
import dev.fnc314.aijobtracker.frontend.core.designsystem.LocalWindowSizeClass
import dev.fnc314.aijobtracker.frontend.core.designsystem.WindowWidthSizeClass
import dev.fnc314.aijobtracker.frontend.core.designsystem.componentSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.core.navigation.LocalTopBarTitleSummarySlot
import dev.fnc314.aijobtracker.frontend.core.widgets.EmptyStateWidget
import dev.fnc314.aijobtracker.frontend.core.widgets.ErrorBannerWidget
import dev.fnc314.aijobtracker.frontend.core.widgets.JobApplicationCard
import dev.fnc314.aijobtracker.frontend.core.widgets.LoadingWidget
import dev.fnc314.aijobtracker.frontend.core.widgets.TooltipIconButton
import dev.fnc314.aijobtracker.frontend.core.widgets.TopLevelCardSurfaceVariant
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.component.FilterMenu
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.component.JobApplicationsSectionHeader
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.component.JobApplicationsSummaryMenu
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.ui.component.SortMenu
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_empty_message
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_error_prefix
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_jump_to_top_tooltip
import dev.fnc314.aijobtracker.frontend.features_job_applications_list_ui.generated.resources.list_tooltip_refresh
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * Main dashboard screen displaying the collection of tracked job applications in an adaptive list or grid.
 *
 * Automatically adapts between single-column lists on [WindowWidthSizeClass.Compact] viewports and multi-column
 * responsive grids on [WindowWidthSizeClass.Medium] and [WindowWidthSizeClass.Expanded] displays.
 *
 * @param onApplicationClick Callback invoked when user selects an application card, passing its slug/UUID.
 * @param modifier Layout modifier applied to the screen root.
 * @param viewModel Backing [JobApplicationsListViewModel] instance resolved via Koin.
 * @param settings Active user preferences [AppSettings].
 * @param onAddApplicationClick Callback invoked to navigate to the Add Application screen.
 * @param onAddLeadClick Callback invoked to navigate to the Add Lead screen.
 * @param onEditsClick Callback invoked to navigate to the Pending Edits screen.
 * @param onSettingsClick Callback invoked to open application preferences.
 * @param onSettingsChange Callback invoked when settings are modified.
 */
@Composable
public fun JobApplicationsListScreen(
  onApplicationClick: (String) -> Unit,
  modifier: Modifier = Modifier,
  viewModel: JobApplicationsListViewModel = koinViewModel(),
  settings: AppSettings = AppSettings(),
  onAddApplicationClick: () -> Unit = {},
  onAddLeadClick: () -> Unit = {},
  onEditsClick: () -> Unit = {},
  onSettingsClick: () -> Unit = {},
  onSettingsChange: (AppSettings) -> Unit = {},
) {
  val state by viewModel.uiState.collectAsState()
  val titleSummarySlot = LocalTopBarTitleSummarySlot.current

  var lastContent by remember { mutableStateOf<JobApplicationsListUiState.Content?>(null) }
  LaunchedEffect(state) {
    if (state is JobApplicationsListUiState.Content) {
      lastContent = state as JobApplicationsListUiState.Content
    }
  }

  // Publish summary content to the top app bar title dropdown when applications are loaded
  val currentApplications =
    (state as? JobApplicationsListUiState.Content)?.applications
      ?: lastContent?.applications
  val currentApps by rememberUpdatedState(currentApplications)
  SideEffect {
    if (currentApps != null) {
      titleSummarySlot.summary.value = { onDismiss ->
        JobApplicationsSummaryMenu(
          applications = currentApps!!,
          onDismiss = onDismiss,
        )
      }
    } else {
      titleSummarySlot.summary.value = null
    }
  }

  when (val s = state) {
    JobApplicationsListUiState.Loading -> {
      LoadingWidget(modifier = modifier)
    }

    is JobApplicationsListUiState.Error -> {
      ErrorBannerWidget(
        message = stringResource(Res.string.list_error_prefix, s.message),
        onRetry = { viewModel.onIntent(JobApplicationsListUiIntent.Refresh) },
        modifier = modifier.padding(MaterialTheme.spacing.medium),
      )
    }

    is JobApplicationsListUiState.Content -> {
      JobApplicationsListContent(
        content = s,
        onIntent = viewModel::onIntent,
        modifier = modifier,
      )
    }

    is JobApplicationsListUiState.NavigateToDetail -> {
      LaunchedEffect(s) {
        onApplicationClick(s.applicationId)
        viewModel.onIntent(JobApplicationsListUiIntent.ResetNavigation)
      }
      lastContent?.let { content ->
        JobApplicationsListContent(
          content = content,
          onIntent = viewModel::onIntent,
          modifier = modifier,
        )
      }
    }

    JobApplicationsListUiState.NavigateToAddApplication -> {
      LaunchedEffect(s) {
        onAddApplicationClick()
        viewModel.onIntent(JobApplicationsListUiIntent.ResetNavigation)
      }
      lastContent?.let { content ->
        JobApplicationsListContent(
          content = content,
          onIntent = viewModel::onIntent,
          modifier = modifier,
        )
      }
    }

    JobApplicationsListUiState.NavigateToAddLead -> {
      LaunchedEffect(s) {
        onAddLeadClick()
        viewModel.onIntent(JobApplicationsListUiIntent.ResetNavigation)
      }
      lastContent?.let { content ->
        JobApplicationsListContent(
          content = content,
          onIntent = viewModel::onIntent,
          modifier = modifier,
        )
      }
    }

    JobApplicationsListUiState.NavigateToEdits -> {
      LaunchedEffect(s) {
        onEditsClick()
        viewModel.onIntent(JobApplicationsListUiIntent.ResetNavigation)
      }
      lastContent?.let { content ->
        JobApplicationsListContent(
          content = content,
          onIntent = viewModel::onIntent,
          modifier = modifier,
        )
      }
    }

    JobApplicationsListUiState.NavigateToSettings -> {
      LaunchedEffect(s) {
        onSettingsClick()
        viewModel.onIntent(JobApplicationsListUiIntent.ResetNavigation)
      }
      lastContent?.let { content ->
        JobApplicationsListContent(
          content = content,
          onIntent = viewModel::onIntent,
          modifier = modifier,
        )
      }
    }
  }
}

/** Renders the toolbar, pull-to-refresh container, and responsive grouped list/grid for [content]. */
@Composable
internal fun JobApplicationsListContent(
  content: JobApplicationsListUiState.Content,
  onIntent: (JobApplicationsListUiIntent) -> Unit,
  modifier: Modifier = Modifier,
) {
  val windowSizeClass = LocalWindowSizeClass.current
  val isCompact = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Compact
  val coroutineScope = rememberCoroutineScope()

  val listState = rememberLazyListState()
  val gridState = rememberLazyGridState()

  // Track collapsed section orders (1=Interviewing, 2=In Draft, 3=Applied, 4=Rejected)
  var collapsedSections by rememberSaveable { mutableStateOf(setOf<Int>()) }

  // Reset scroll to top whenever the filter or sorting configuration changes
  LaunchedEffect(content.statusFilter, content.ageFilter, content.sortColumn, content.sortAscending) {
    if (isCompact) {
      listState.scrollToItem(0)
    } else {
      gridState.scrollToItem(0)
    }
  }

  // Group applications into prioritized categories: 1=Interviewing, 2=In Draft, 3=Applied, 4=Rejected
  val groupedApplications: Map<Int, List<JobApplicationItemUiModel>> =
    remember(content.applications) {
      content.applications
        .groupBy { it.status.sectionOrder }
        .entries
        .sortedBy { it.key }
        .associate { it.key to it.value }
    }
  val activeSections =
    remember(groupedApplications) {
      groupedApplications.keys.toList()
    }

  // Calculate item index offsets for jumping between sections
  val sectionOffsets =
    remember(groupedApplications, collapsedSections) {
      val offsets = mutableMapOf<Int, Int>()
      var accumulated = 0
      groupedApplications.forEach { (sectionOrder, apps) ->
        offsets[sectionOrder] = accumulated
        // 1 item for the header + (if expanded, N items for the application cards)
        val sectionItemCount = if (sectionOrder in collapsedSections) 0 else apps.size
        accumulated += 1 + sectionItemCount
      }
      offsets
    }

  Box(
    modifier = modifier.fillMaxSize(),
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
    ) {
      // Toolbar row: FilterMenu opposite SortMenu & Action buttons
      Row(
        modifier =
        Modifier
          .fillMaxWidth()
          .padding(
            horizontal = MaterialTheme.spacing.medium,
            vertical = MaterialTheme.spacing.extraSmall,
          ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FilterMenu(
          selectedStatus = content.statusFilter,
          selectedAge = content.ageFilter,
          onFilterChange = { status, age ->
            onIntent(JobApplicationsListUiIntent.ChangeFilter(status, age))
          },
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
        ) {
          SortMenu(
            sortColumn = content.sortColumn,
            sortAscending = content.sortAscending,
            onSortChange = { col, asc ->
              onIntent(JobApplicationsListUiIntent.ChangeSort(col, asc))
            },
          )
          TooltipIconButton(
            tooltip = stringResource(Res.string.list_tooltip_refresh),
            icon = Icons.Default.Refresh,
            onClick = {
              onIntent(JobApplicationsListUiIntent.Refresh)
            },
          )
        }
      }

      // Content with pull-to-refresh
      PullToRefreshBox(
        isRefreshing = content.isRefreshing,
        onRefresh = { onIntent(JobApplicationsListUiIntent.Refresh) },
        modifier = Modifier.fillMaxSize(),
      ) {
        if (content.applications.isEmpty()) {
          EmptyStateWidget(
            title = stringResource(Res.string.list_empty_message),
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          val listPadding =
            PaddingValues(
              start = MaterialTheme.spacing.medium,
              top = MaterialTheme.spacing.small,
              end = MaterialTheme.spacing.medium,
              bottom = MaterialTheme.spacing.medium,
            )

          when (windowSizeClass.widthSizeClass) {
            WindowWidthSizeClass.Compact -> {
              LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = listPadding,
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
              ) {
                groupedApplications.forEach { (sectionOrder, apps) ->
                  val isExpanded = sectionOrder !in collapsedSections
                  stickyHeader(
                    key = "header_$sectionOrder",
                    contentType = "section_header",
                  ) {
                    JobApplicationsSectionHeader(
                      sectionOrder = sectionOrder,
                      count = apps.size,
                      isExpanded = isExpanded,
                      onToggleExpand = {
                        collapsedSections =
                          if (isExpanded) {
                            collapsedSections + sectionOrder
                          } else {
                            collapsedSections - sectionOrder
                          }
                      },
                    )
                  }

                  if (isExpanded) {
                    items(
                      items = apps,
                      key = { it.id },
                      contentType = { "application_card" },
                    ) { item ->
                      JobApplicationCard(
                        model = item.toCardUiModel(),
                        onApplicationClick = { onIntent(item.onClickIntent) },
                        modifier = Modifier,
                        variant =
                        when (sectionOrder) {
                          1 -> TopLevelCardSurfaceVariant.Highlighted
                          2 -> TopLevelCardSurfaceVariant.FilledTonal
                          3 -> TopLevelCardSurfaceVariant.FilledTonal
                          4 -> TopLevelCardSurfaceVariant.Surface
                          5 -> TopLevelCardSurfaceVariant.Surface
                          else -> TopLevelCardSurfaceVariant.FilledTonal
                        },
                      )
                    }
                  }
                }
              }
            }

            WindowWidthSizeClass.Medium -> {
              LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = listPadding,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
              ) {
                groupedApplications.forEach { (sectionOrder, apps) ->
                  val isExpanded = sectionOrder !in collapsedSections
                  item(
                    key = "header_$sectionOrder",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "section_header",
                  ) {
                    JobApplicationsSectionHeader(
                      sectionOrder = sectionOrder,
                      count = apps.size,
                      isExpanded = isExpanded,
                      onToggleExpand = {
                        collapsedSections =
                          if (isExpanded) {
                            collapsedSections + sectionOrder
                          } else {
                            collapsedSections - sectionOrder
                          }
                      },
                    )
                  }

                  if (isExpanded) {
                    items(
                      items = apps,
                      key = { it.id },
                      contentType = { "application_card" },
                    ) { item ->
                      JobApplicationCard(
                        model = item.toCardUiModel(),
                        onApplicationClick = { onIntent(item.onClickIntent) },
                        modifier = Modifier,
                        variant =
                        when (sectionOrder) {
                          1 -> TopLevelCardSurfaceVariant.Highlighted
                          2 -> TopLevelCardSurfaceVariant.FilledTonal
                          3 -> TopLevelCardSurfaceVariant.FilledTonal
                          4 -> TopLevelCardSurfaceVariant.Surface
                          5 -> TopLevelCardSurfaceVariant.Surface
                          else -> TopLevelCardSurfaceVariant.FilledTonal
                        },
                      )
                    }
                  }
                }
              }
            }

            WindowWidthSizeClass.Expanded -> {
              LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = MaterialTheme.componentSizes.listCardAdaptiveMin),
                modifier = Modifier.fillMaxSize(),
                contentPadding = listPadding,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
              ) {
                groupedApplications.forEach { (sectionOrder, apps) ->
                  val isExpanded = sectionOrder !in collapsedSections
                  item(
                    key = "header_$sectionOrder",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "section_header",
                  ) {
                    JobApplicationsSectionHeader(
                      sectionOrder = sectionOrder,
                      count = apps.size,
                      isExpanded = isExpanded,
                      onToggleExpand = {
                        collapsedSections =
                          if (isExpanded) {
                            collapsedSections + sectionOrder
                          } else {
                            collapsedSections - sectionOrder
                          }
                      },
                    )
                  }

                  if (isExpanded) {
                    items(
                      items = apps,
                      key = { it.id },
                      contentType = { "application_card" },
                    ) { item ->
                      JobApplicationCard(
                        model = item.toCardUiModel(),
                        onApplicationClick = { onIntent(item.onClickIntent) },
                        modifier = Modifier,
                        variant =
                        when (sectionOrder) {
                          1 -> TopLevelCardSurfaceVariant.Highlighted
                          2 -> TopLevelCardSurfaceVariant.FilledTonal
                          3 -> TopLevelCardSurfaceVariant.FilledTonal
                          4 -> TopLevelCardSurfaceVariant.Surface
                          5 -> TopLevelCardSurfaceVariant.Surface
                          else -> TopLevelCardSurfaceVariant.FilledTonal
                        },
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
