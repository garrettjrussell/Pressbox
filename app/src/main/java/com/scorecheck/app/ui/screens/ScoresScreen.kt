package com.scorecheck.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import com.scorecheck.app.ui.components.icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.scorecheck.app.ui.components.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.scorecheck.app.data.FeedView
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.GameState
import com.scorecheck.app.data.RefreshInterval
import com.scorecheck.app.data.Week
import com.scorecheck.app.ui.ScoresViewModel
import com.scorecheck.app.ui.components.EmptyState
import com.scorecheck.app.ui.components.FeedGameCard
import com.scorecheck.app.ui.components.FilterBar
import com.scorecheck.app.ui.components.NoFavoritesYet
import com.scorecheck.app.ui.components.SectionHeader
import com.scorecheck.app.ui.components.columns
import com.scorecheck.app.ui.components.fullWidthItem
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dayFormat = DateTimeFormatter.ofPattern("EEEE, MMM d")

/**
 * A football league's scores for the chosen season and week: live games, then upcoming and final
 * games by day. The week in progress refreshes on the user's timer; past weeks load once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScoresScreen(
    viewModel: ScoresViewModel,
    contentPadding: PaddingValues,
    refresh: RefreshInterval,
    favoriteIds: Set<String>,
    view: FeedView,
    onViewChange: (FeedView) -> Unit = {},
    /** Show the excitement heartbeat on live games. */
    showHeartbeat: Boolean = true,
    /** Overrides [refresh] (demo mode polls every couple of seconds). */
    pollMillis: Long? = null,
    /** Show Upset tags. */
    showUpsets: Boolean = true,
    onGameClick: (Game) -> Unit,
) {
    val state by viewModel.scores.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val shown = remember(state.games, filters, favoriteIds) { filters.apply(state.games, favoriteIds) }
    val divisions by viewModel.divisions.collectAsStateWithLifecycle()
    // Every live game's heartbeat, from the score, clock and its game feed's scoring plays.
    val timelines by viewModel.timelines.collectAsStateWithLifecycle()
    val race by viewModel.divisionRace.collectAsStateWithLifecycle()
    val playoffRanks by viewModel.playoffRanks.collectAsStateWithLifecycle()
    val playoff = remember(playoffRanks, state.season) { com.scorecheck.app.data.Playoff(playoffRanks, com.scorecheck.app.data.Playoff.fieldFor(state.season)) }
    val college = viewModel.league == com.scorecheck.app.data.League.COLLEGE_FOOTBALL || viewModel.league == com.scorecheck.app.data.League.COLLEGE_BASKETBALL
    // Upcoming games with something on the line: the playoff picture first, then the division
    // (pros) or conference (college) race.
    val raceTags = remember(state.games, divisions, race, playoff) {
        // Upcoming and live: the stakes stay on the card while the game is on.
        state.games.filter { it.state == GameState.PRE || it.state == GameState.LIVE }.mapNotNull { g ->
            val inRace = g.away.id in race || g.home.id in race
            val sameGroup = if (college) g.conferenceGame else divisions[g.away.id] != null && divisions[g.away.id] == divisions[g.home.id]
            val tag = com.scorecheck.app.data.GameRules.playoffTag(g, playoff)
                ?: if (inRace && sameGroup) (if (college) "Conf race" else "Division race") else null
            tag?.let { g.id to it }
        }.toMap()
    }
    val excitement = remember(state.games, timelines, showHeartbeat, divisions, race, playoff) {
        if (!showHeartbeat) emptyMap()
        else state.games.mapNotNull { g ->
            com.scorecheck.app.data.GameRules.excitement(g, viewModel.league, timelines[g.id], divisions, race, playoff)?.let { g.id to it.level }
        }.toMap()
    }
    // Upsets: live games where the favorite is losing, finished ones the underdog won.
    val upsetLevels = remember(state.games, showUpsets) {
        if (!showUpsets) emptyMap()
        else state.games.mapNotNull { g -> com.scorecheck.app.data.GameRules.upsetLevel(g, viewModel.league)?.let { g.id to it } }.toMap()
    }
    // "Divisional" / "Conference" on every game it applies to, finished ones included.
    val matchupLabels = remember(state.games, divisions) {
        state.games.mapNotNull { g -> com.scorecheck.app.data.GameRules.matchupLabel(g, viewModel.league, divisions)?.let { g.id to it } }.toMap()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    // Every time the app comes to the foreground (or this tab appears), refresh right away.
    LaunchedEffect(lifecycleOwner, viewModel) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.onForeground() }
    }

    // Poll only while the week in progress is on screen and the app is in the foreground.
    val intervalMs = pollMillis ?: refresh.millis
    LaunchedEffect(lifecycleOwner, intervalMs, viewModel, state.isCurrentWeek) {
        if (intervalMs == null || !state.isCurrentWeek) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(intervalMs)
                viewModel.autoRefresh()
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
            leading = {
                // View chip: shows the current layout; each tap steps to the next one
                // (standard, standard without field, grid, large grid, then back).
                val next = FeedView.entries[(view.ordinal + 1) % FeedView.entries.size]
                androidx.compose.material3.FilterChip(
                    selected = false,
                    onClick = { onViewChange(next) },
                    label = {
                        Icon(
                            view.icon,
                            contentDescription = "View: ${view.label}. Tap for ${next.label.lowercase()}",
                            modifier = Modifier.size(androidx.compose.material3.FilterChipDefaults.IconSize),
                        )
                    },
                )
            },
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            WeekDropdown(
                state.selectedWeek, state.weeks, state.currentWeekKey.takeIf { state.season == state.currentSeason },
                currentLabel = if (viewModel.league.byDay) "today" else "this week",
                onPick = viewModel::selectWeek,
            )
            // Quick way back to the week in progress, shown when looking at another week or season.
            if (!state.isCurrentWeek && state.currentSeason != null) {
                FilledTonalIconButton(onClick = viewModel::goToCurrentWeek, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Filled.Today,
                        contentDescription = if (viewModel.league.byDay) "Back to today" else "Back to this week",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            SeasonDropdown(state.season, state.seasons, viewModel.league::seasonLabel, viewModel::selectSeason)
            // Standings, polls and rankings for this sport.
            androidx.compose.material3.FilterChip(
                selected = false,
                onClick = viewModel::openStandings,
                label = { Text("Standings", maxLines = 1) },
                leadingIcon = {
                    Icon(Icons.Outlined.Leaderboard, contentDescription = null, modifier = Modifier.size(androidx.compose.material3.FilterChipDefaults.IconSize))
                },
            )
        }
        Box(Modifier.fillMaxWidth().height(4.dp)) {
            if (state.loading && !state.refreshing && state.lastUpdated == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        CompositionLocalProvider(
            com.scorecheck.app.ui.components.LocalExcitement provides excitement,
            com.scorecheck.app.ui.components.LocalRaceTags provides raceTags,
            com.scorecheck.app.ui.components.LocalUpsetLevels provides upsetLevels,
            com.scorecheck.app.ui.components.LocalMatchupLabels provides matchupLabels,
        ) {
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = { viewModel.refresh(manual = true) },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyVerticalGrid(
                columns = view.columns,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.error != null && state.games.isEmpty() -> fullWidthItem {
                        EmptyState(
                            icon = Icons.Outlined.CloudOff,
                            title = "Couldn't load scores",
                            message = state.error,
                            actionLabel = "Try again",
                            onAction = { viewModel.refresh(manual = true) },
                        )
                    }
                    state.lastUpdated == null -> {}
                    filters.favoritesOnly && favoriteIds.isEmpty() -> fullWidthItem { NoFavoritesYet() }
                    shown.isEmpty() -> fullWidthItem {
                        EmptyState(
                            icon = Icons.Outlined.EventBusy,
                            title = when {
                                filters.favoritesOnly -> "No favorites playing this week"
                                filters.topTwentyFiveOnly -> "No ranked teams this week"
                                else -> "No games this week"
                            },
                        )
                    }
                    else -> {
                        // Most exciting first (Nail-biter, Racing, Tense, then the flatlines), in time order within each.
                        val live = shown.filter { it.state == GameState.LIVE }
                            .sortedByDescending { excitement[it.id]?.ordinal ?: 0 }
                        val upcoming = shown.filter { it.state == GameState.PRE || it.state == GameState.POSTPONED }
                        val finals = shown.filter { it.state == GameState.FINAL }
                        gameSection("Live now · ${live.size}", live, view, favoriteIds, onGameClick)
                        byDay(upcoming, newestFirst = false).forEach { (day, games) ->
                            gameSection("Upcoming · ${day.label()}", games, view, favoriteIds, onGameClick)
                        }
                        byDay(finals, newestFirst = true).forEach { (day, games) ->
                            gameSection("Final · ${day.label()}", games, view, favoriteIds, onGameClick)
                        }
                    }
                }
            }
        }
        } // tags
    }
}

private fun byDay(games: List<Game>, newestFirst: Boolean): List<Pair<LocalDate?, List<Game>>> {
    val grouped = games.groupBy { it.startTime?.atZone(ZoneId.systemDefault())?.toLocalDate() }.toList()
    return if (newestFirst) grouped.sortedByDescending { it.first } else grouped.sortedBy { it.first }
}

private fun LocalDate?.label(): String = this?.format(dayFormat) ?: "Date TBD"

private fun LazyGridScope.gameSection(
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

/**
 * "Week 13 ▾" (or "Sat, Nov 28 ▾" for basketball): every week or game day of the season; the
 * current one is marked. Opens scrolled to the selected entry (a basketball season has ~150 days).
 */
@Composable
private fun WeekDropdown(selected: Week?, weeks: List<Week>, currentKey: String?, currentLabel: String, onPick: (Week) -> Unit) {
    var open by remember { mutableStateOf(false) }
    // Latest first, back to the start of the season; the menu opens on the selected entry.
    val listed = remember(weeks) { weeks.asReversed() }
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    LaunchedEffect(open) {
        if (open) {
            val index = listed.indexOfFirst { it.key == selected?.key }.coerceAtLeast(0)
            // Roughly one menu row per entry; leave two rows above the selection visible.
            scroll.scrollTo(with(density) { ((index - 2).coerceAtLeast(0) * 52).dp.roundToPx() })
        }
    }
    Box {
        FilterChip(
            selected = true,
            onClick = { if (weeks.isNotEmpty()) open = true },
            label = { Text(selected?.label ?: "Week", maxLines = 1) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose week") },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, scrollState = scroll, modifier = Modifier.heightIn(max = 420.dp)) {
            listed.forEach { w ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(w.label + if (w.key == currentKey) "  ·  $currentLabel" else "")
                            w.detail?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    },
                    onClick = { open = false; onPick(w) },
                    trailingIcon = if (w.key == selected?.key) { { Icon(Icons.Filled.Check, contentDescription = "Selected") } } else null,
                )
            }
        }
    }
}

/** "2026 ▾" (or "2026–27 ▾"): this season and the four before it. */
@Composable
private fun SeasonDropdown(season: Int?, seasons: List<Int>, label: (Int) -> String, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = true,
            onClick = { if (seasons.isNotEmpty()) open = true },
            label = { Text(season?.let(label) ?: "Season", maxLines = 1) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose season") },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            seasons.forEach { y ->
                DropdownMenuItem(
                    text = { Text("${label(y)} season") },
                    onClick = { open = false; onPick(y) },
                    trailingIcon = if (y == season) { { Icon(Icons.Filled.Check, contentDescription = "Selected") } } else null,
                )
            }
        }
    }
}
