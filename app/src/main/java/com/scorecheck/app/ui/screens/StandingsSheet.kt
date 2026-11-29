package com.scorecheck.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.League
import com.scorecheck.app.data.Poll
import com.scorecheck.app.data.StandingRow
import com.scorecheck.app.data.StandingsGroup
import com.scorecheck.app.data.TeamScore
import com.scorecheck.app.data.standingsColumns
import com.scorecheck.app.ui.PostseasonRound
import com.scorecheck.app.ui.StandingsTab
import com.scorecheck.app.ui.StandingsUiState
import com.scorecheck.app.ui.components.EmptyState
import com.scorecheck.app.ui.components.GameCard
import com.scorecheck.app.ui.components.TeamLogo
import com.scorecheck.app.ui.components.Text

private val WinGreen = Color(0xFF4CC38A)
private val LossRed = Color(0xFFE5484D)

/**
 * Standings, polls and the postseason for one league, in a swipe-away card like the game pop-up.
 * Tapping a team opens its schedule; tapping a postseason game opens the game.
 */
@Composable
fun StandingsDialog(
    state: StandingsUiState,
    league: League,
    tabs: List<StandingsTab>,
    favoriteIds: Set<String>,
    onTab: (StandingsTab) -> Unit,
    onGroup: (String) -> Unit,
    onRetry: () -> Unit,
    onTeamClick: (TeamScore) -> Unit,
    onGameClick: (Game) -> Unit,
    onDismiss: () -> Unit,
    onVisibility: (Float) -> Unit = {},
) {
    SwipeAwayCardDialog(onDismiss = onDismiss, onVisibility = onVisibility) { dismiss, modifier ->
        StandingsCard(state, league, tabs, favoriteIds, onTab, onGroup, onRetry, onTeamClick, onGameClick, dismiss, modifier)
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun StandingsCard(
    state: StandingsUiState,
    league: League,
    tabs: List<StandingsTab>,
    favoriteIds: Set<String>,
    onTab: (StandingsTab) -> Unit,
    onGroup: (String) -> Unit,
    onRetry: () -> Unit,
    onTeamClick: (TeamScore) -> Unit,
    onGameClick: (Game) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = modifier,
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(state.tab.label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(league.displayName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
        }
        if (tabs.size > 1) {
            PrimaryTabRow(selectedTabIndex = tabs.indexOf(state.tab).coerceAtLeast(0), containerColor = Color.Transparent, divider = {}) {
                tabs.forEach { t ->
                    Tab(
                        selected = t == state.tab,
                        onClick = { onTab(t) },
                        text = { Text(t.label, style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                        selectedContentColor = MaterialTheme.colorScheme.primary,
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        // College standings go one conference at a time.
        if (state.tab == StandingsTab.STANDINGS && league.hasConferencePicker) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                league.conferences.drop(1).forEach { c ->
                    FilterChip(selected = c.id == state.groupId, onClick = { c.id?.let(onGroup) }, label = { Text(c.name, maxLines = 1) })
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(3.dp)) {
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.heightIn(min = 240.dp),
        ) {
            val error = state.error
            when {
                error != null -> item {
                    EmptyState(icon = Icons.Outlined.CloudOff, title = "Couldn't load ${state.tab.label.lowercase()}", message = error, actionLabel = "Try again", onAction = onRetry)
                }
                state.tab == StandingsTab.STANDINGS -> state.groups?.let { groups ->
                    if (groups.isEmpty()) item { Quiet("No standings yet") }
                    items(groups, key = { "g-${it.name}" }) { g -> StandingsTable(g, league, favoriteIds, onTeamClick) }
                }
                state.tab == StandingsTab.RANKINGS -> state.polls?.let { polls ->
                    if (polls.isEmpty()) item { Quiet("No polls out yet") } else item { Polls(polls, favoriteIds, onTeamClick) }
                }
                state.tab == StandingsTab.POSTSEASON -> state.postseason?.let { rounds ->
                    if (rounds.isEmpty()) item { Quiet("The postseason schedule isn't out yet") }
                    rounds.forEach { round ->
                        item(key = "r-${round.name}") { Text(round.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp)) }
                        items(round.games, key = { "p-${it.id}" }) { g -> PostseasonGame(g, round, favoriteIds, onGameClick) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Quiet(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
}

@Composable
private fun boxColors() = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.035f) to MaterialTheme.colorScheme.outlineVariant

/** A faint box like the scoring summary's periods. */
@Composable
private fun SectionBox(content: @Composable () -> Unit) {
    val (fill, line) = boxColors()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(fill)
            .border(1.dp, line, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) { content() }
}

/** One conference, division or league: a header row of column names, then a row per team. */
@Composable
private fun StandingsTable(group: StandingsGroup, league: League, favoriteIds: Set<String>, onTeamClick: (TeamScore) -> Unit) {
    val columns = league.standingsColumns()
    fun width(label: String): Dp = when (label) { "Overall", "W-D-L" -> 56.dp; "W-L" -> 52.dp; else -> 40.dp }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    SectionBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(group.name, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            columns.forEach { c -> Text(c.label, Modifier.width(width(c.label)), style = MaterialTheme.typography.labelSmall, color = muted, textAlign = TextAlign.End) }
        }
        HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
        group.rows.forEachIndexed { i, row ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onTeamClick(row.toTeam()) }
                    .padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${row.position ?: (i + 1)}", Modifier.width(20.dp), style = MaterialTheme.typography.labelMedium, color = muted)
                TeamLogo(row.logoUrl, 18.dp)
                Spacer(Modifier.width(8.dp))
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(row.name, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    row.clincher?.let { Text(" $it", style = MaterialTheme.typography.labelSmall, color = muted) }
                    if (row.teamId in favoriteIds) {
                        Icon(Icons.Filled.Star, contentDescription = "Favorite", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.padding(start = 4.dp).size(12.dp))
                    }
                }
                columns.forEach { c ->
                    val v = c.types.firstNotNullOfOrNull { row.stats[it]?.takeIf { s -> s.isNotBlank() } } ?: "–"
                    Text(v, Modifier.width(width(c.label)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.End, maxLines = 1)
                }
            }
        }
    }
}

/** Polls: pick one (CFP committee, AP, Coaches), then rank, movement, team, record, points. */
@Composable
private fun Polls(polls: List<Poll>, favoriteIds: Set<String>, onTeamClick: (TeamScore) -> Unit) {
    var picked by remember(polls) { mutableIntStateOf(0) }
    val poll = polls.getOrNull(picked) ?: return
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            polls.forEachIndexed { i, p -> FilterChip(selected = i == picked, onClick = { picked = i }, label = { Text(p.name, maxLines = 1) }) }
        }
        SectionBox {
            poll.ranks.forEach { r ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onTeamClick(TeamScore(r.teamId, r.name, r.name, "", r.logoUrl, null, null, r.rank, r.record, false, false, false)) }
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${r.rank}", Modifier.width(24.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    Movement(r.rank, r.previous)
                    TeamLogo(r.logoUrl, 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(r.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (r.teamId in favoriteIds) Icon(Icons.Filled.Star, contentDescription = "Favorite", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.padding(end = 6.dp).size(12.dp))
                    r.record?.let { Text(it, Modifier.width(44.dp), style = MaterialTheme.typography.bodySmall, color = muted, textAlign = TextAlign.End) }
                    Text(
                        listOfNotNull(r.points, r.firstPlaceVotes?.let { "($it)" }).joinToString(" "),
                        Modifier.width(64.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = muted,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Up or down since last week, or new to the poll. */
@Composable
private fun Movement(rank: Int, previous: Int?) {
    Box(Modifier.width(30.dp), contentAlignment = Alignment.CenterStart) {
        when {
            previous == null -> Text("new", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            previous > rank -> Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.ArrowDropUp, contentDescription = "Up", tint = WinGreen, modifier = Modifier.size(16.dp))
                Text("${previous - rank}", style = MaterialTheme.typography.labelSmall, color = WinGreen)
            }
            previous < rank -> Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.ArrowDropDown, contentDescription = "Down", tint = LossRed, modifier = Modifier.size(16.dp))
                Text("${rank - previous}", style = MaterialTheme.typography.labelSmall, color = LossRed)
            }
            else -> Text("–", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A postseason game: its bowl or round name, then the usual game card. */
@Composable
private fun PostseasonGame(game: Game, round: PostseasonRound, favoriteIds: Set<String>, onGameClick: (Game) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        game.note?.takeIf { it != round.name }?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        GameCard(game, favoriteIds, onClick = { onGameClick(game) })
    }
}

private fun StandingRow.toTeam() = TeamScore(
    id = teamId, name = name, shortName = name, abbreviation = abbreviation, logoUrl = logoUrl,
    color = null, score = null, rank = null, record = stats["total"], isHome = false, isWinner = false, hasPossession = false,
)
