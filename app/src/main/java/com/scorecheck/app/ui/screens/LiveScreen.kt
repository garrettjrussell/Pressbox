package com.scorecheck.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.runtime.remember
import com.scorecheck.app.ui.components.FilterBar
import com.scorecheck.app.ui.components.NoFavoritesYet
import com.scorecheck.app.ui.liveSections
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import com.scorecheck.app.ui.components.FeedGameCard
import com.scorecheck.app.ui.components.columns
import com.scorecheck.app.ui.components.fullWidthItem
import com.scorecheck.app.data.FeedView
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.SportsFootball
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.RefreshInterval
import com.scorecheck.app.ui.ScoresViewModel
import com.scorecheck.app.ui.components.EmptyState
import com.scorecheck.app.ui.components.GameCard
import com.scorecheck.app.ui.components.SectionHeader
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val MAX_UPCOMING = 8
private val updatedFormat = DateTimeFormatter.ofPattern("h:mm:ss a")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveScreen(
    viewModel: ScoresViewModel,
    contentPadding: PaddingValues,
    refresh: RefreshInterval,
    favoriteIds: Set<String>,
    view: FeedView,
    onGameClick: (Game) -> Unit,
) {
    val state by viewModel.live.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val (live, upcoming, finals) = remember(state.games, filters, favoriteIds) { filters.apply(state.games, favoriteIds).liveSections() }

    // Poll for fresh scores only while the screen is visible and the app is in the foreground.
    val lifecycleOwner = LocalLifecycleOwner.current
    val intervalMs = refresh.millis
    // Keyed on the ViewModel too: switching sport tabs swaps it, and the loop must follow the
    // sport on screen (otherwise it keeps refreshing the previous sport).
    LaunchedEffect(lifecycleOwner, intervalMs, viewModel) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.refreshLive()
            if (intervalMs == null) return@repeatOnLifecycle // Manual: load on open, then only on pull.
            while (true) {
                delay(intervalMs)
                viewModel.refreshLive()
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding())) {
    FilterBar(
        filters = filters,
        conferences = viewModel.conferences,
        onConference = viewModel::setConference,
        onTopTwentyFive = viewModel::setTopTwentyFiveOnly,
        onFavorites = viewModel::setFavoritesOnly,
        showTopTwentyFive = viewModel.league.hasRankings,
    )
    PullToRefreshBox(
        // Spinner for the first load and for user pulls; it must go true then false so it hides again.
        isRefreshing = state.refreshing || (state.loading && state.lastUpdated == null),
        onRefresh = { viewModel.refreshLive(manual = true) },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyVerticalGrid(
            columns = view.columns,
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = 4.dp,
                bottom = contentPadding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            state.lastUpdated?.let { updated ->
                fullWidthItem {
                    Text(
                        listOfNotNull(
                            state.weekLabel,
                            "Updated ${updated.atZone(ZoneId.systemDefault()).format(updatedFormat)}",
                            if (refresh.millis == null) "Auto-refresh off" else "Every ${refresh.label}",
                        )
                            .joinToString("  ·  "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.error != null && state.lastUpdated == null) {
                fullWidthItem {
                    EmptyState(
                        icon = Icons.Outlined.CloudOff,
                        title = "Couldn't load scores",
                        message = state.error,
                        actionLabel = "Try again",
                        onAction = viewModel::refreshLive,
                    )
                }
                return@LazyVerticalGrid
            }
            if (state.lastUpdated == null) return@LazyVerticalGrid

            if (filters.favoritesOnly && favoriteIds.isEmpty()) {
                fullWidthItem { NoFavoritesYet() }
                return@LazyVerticalGrid
            }
            if (live.isEmpty()) {
                fullWidthItem {
                    EmptyState(
                        icon = Icons.Outlined.SportsFootball,
                        title = if (filters.favoritesOnly) "No favorites playing right now" else "No games in progress",
                        message = "Live games show up here automatically at kickoff.",
                    )
                }
            } else {
                section("Live now · ${live.size}", live, view, favoriteIds, onGameClick)
            }
            section("Up next", upcoming.take(MAX_UPCOMING), view, favoriteIds, onGameClick)
            section("Final this week", finals, view, favoriteIds, onGameClick)
        }
    }
    }
}

private fun LazyGridScope.section(
    title: String,
    games: List<Game>,
    view: FeedView,
    favoriteIds: Set<String>,
    onGameClick: (Game) -> Unit,
) {
    if (games.isEmpty()) return
    fullWidthItem(key = "header-$title", contentType = "header") { SectionHeader(title) }
    items(games, key = { "$title-${it.id}" }, contentType = { "game-$view" }) {
        FeedGameCard(it, view, favoriteIds, onClick = { onGameClick(it) })
    }
}
