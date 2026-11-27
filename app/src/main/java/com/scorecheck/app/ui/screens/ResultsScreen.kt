package com.scorecheck.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import com.scorecheck.app.ui.components.FeedGameCard
import com.scorecheck.app.ui.components.columns
import com.scorecheck.app.ui.components.fullWidthItem
import com.scorecheck.app.data.FeedView
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.scorecheck.app.data.Game
import com.scorecheck.app.ui.components.FilterBar
import com.scorecheck.app.ui.components.NoFavoritesYet
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scorecheck.app.ui.ScoresViewModel
import com.scorecheck.app.ui.components.EmptyState
import com.scorecheck.app.ui.components.GameCard
import com.scorecheck.app.ui.components.SectionHeader
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dayFormat = DateTimeFormatter.ofPattern("EEEE, MMMM d")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    viewModel: ScoresViewModel,
    contentPadding: PaddingValues,
    favoriteIds: Set<String>,
    view: FeedView,
    onGameClick: (Game) -> Unit,
) {
    val state by viewModel.results.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val visibleGames = remember(state.games, filters, favoriteIds) { filters.apply(state.games, favoriteIds) }

    Column(Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding())) {
        // Week picker
        val weekListState = rememberLazyListState()
        val selectedIndex = state.weeks.indexOfFirst { it.key == state.selectedWeek?.key }
        LaunchedEffect(selectedIndex, state.weeks.size) {
            if (selectedIndex >= 0) weekListState.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0))
        }
        LazyRow(
            state = weekListState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.weeks, key = { it.key }) { week ->
                FilterChip(
                    selected = week.key == state.selectedWeek?.key,
                    onClick = { viewModel.selectWeek(week) },
                    label = { Text(week.label) },
                )
            }
        }
        FilterBar(
            filters = filters,
            conferences = viewModel.conferences,
            onConference = viewModel::setConference,
            onTopTwentyFive = viewModel::setTopTwentyFiveOnly,
            onFavorites = viewModel::setFavoritesOnly,
        showTopTwentyFive = viewModel.league.hasRankings,
        )
        Box(Modifier.fillMaxWidth()) {
            if (state.loading && !state.refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = viewModel::pullToRefreshResults,
            modifier = Modifier.fillMaxSize(),
        ) {
            val grouped = remember(visibleGames) {
                visibleGames.groupBy { it.startTime?.atZone(ZoneId.systemDefault())?.toLocalDate() }
            }
            LazyVerticalGrid(
                columns = view.columns,
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = 4.dp,
                    bottom = contentPadding.calculateBottomPadding() + 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.error != null -> fullWidthItem {
                        EmptyState(
                            icon = Icons.Outlined.CloudOff,
                            title = "Couldn't load scores",
                            message = state.error,
                            actionLabel = "Try again",
                            onAction = viewModel::retryResults,
                        )
                    }
                    filters.favoritesOnly && favoriteIds.isEmpty() -> fullWidthItem { NoFavoritesYet() }
                    !state.loading && visibleGames.isEmpty() -> fullWidthItem {
                        EmptyState(
                            icon = Icons.Outlined.EventBusy,
                            title = when {
                                filters.favoritesOnly -> "No favorites played this week"
                                filters.topTwentyFiveOnly -> "No ranked teams played"
                                else -> "No games this week"
                            },
                            message = filters.conference.name.takeIf { filters.conference != viewModel.conferences.first() && !filters.favoritesOnly },
                        )
                    }
                    else -> grouped.forEach { (date, games) ->
                        fullWidthItem(key = "day-$date", contentType = "header") { SectionHeader(date?.format(dayFormat) ?: "Date TBD") }
                        items(games, key = { it.id }, contentType = { "game-$view" }) { FeedGameCard(it, view, favoriteIds, onClick = { onGameClick(it) }) }
                    }
                }
            }
        }
    }
}
