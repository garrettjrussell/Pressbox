package com.scorecheck.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
fun ResultsScreen(viewModel: ScoresViewModel, contentPadding: PaddingValues) {
    val state by viewModel.results.collectAsStateWithLifecycle()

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
        Row(Modifier.padding(horizontal = 16.dp)) {
            FilterChip(
                selected = state.topTwentyFiveOnly,
                onClick = { viewModel.setTopTwentyFiveOnly(!state.topTwentyFiveOnly) },
                label = { Text("Top 25") },
                leadingIcon = if (state.topTwentyFiveOnly) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                } else null,
            )
        }
        Box(Modifier.fillMaxWidth()) {
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        PullToRefreshBox(
            isRefreshing = false,
            onRefresh = viewModel::retryResults,
            modifier = Modifier.fillMaxSize(),
        ) {
            val grouped = state.visibleGames.groupBy { it.startTime?.atZone(ZoneId.systemDefault())?.toLocalDate() }
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = 4.dp,
                    bottom = contentPadding.calculateBottomPadding() + 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.error != null -> item {
                        EmptyState(
                            icon = Icons.Outlined.CloudOff,
                            title = "Couldn't load scores",
                            message = state.error,
                            actionLabel = "Try again",
                            onAction = viewModel::retryResults,
                        )
                    }
                    !state.loading && state.visibleGames.isEmpty() -> item {
                        EmptyState(
                            icon = Icons.Outlined.EventBusy,
                            title = if (state.topTwentyFiveOnly) "No ranked teams played" else "No games this week",
                        )
                    }
                    else -> grouped.forEach { (date, games) ->
                        item(key = "day-$date") { SectionHeader(date?.format(dayFormat) ?: "Date TBD") }
                        items(games, key = { it.id }) { GameCard(it) }
                    }
                }
            }
        }
    }
}
