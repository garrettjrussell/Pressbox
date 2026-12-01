package com.scorecheck.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.PlayerStatTable
import com.scorecheck.app.data.TeamPlayerStats
import com.scorecheck.app.ui.components.Text

/** Loads a player's page for the player card; provided where the game pop-up is shown. */
val LocalPlayerLoader = androidx.compose.runtime.staticCompositionLocalOf<(suspend (String) -> com.scorecheck.app.data.PlayerProfile)?> { null }

/**
 * Every player's stats in a card of its own, swiped away from its header like the other cards:
 * a tab per team, then a table per category (passing, rushing… or the one box score). Names stay
 * put on the left; the stat columns scroll sideways together.
 */
@Composable
fun PlayerStatsDialog(game: Game, stats: List<TeamPlayerStats>, onDismiss: () -> Unit) {
    SwipeAwayCardDialog(onDismiss = onDismiss, dragZone = 150.dp) { dismiss, modifier ->
        PlayerStatsCard(game, stats, dismiss, modifier)
    }
}

@Composable
fun PlayerStatsCard(game: Game, stats: List<TeamPlayerStats>, onClose: () -> Unit, modifier: Modifier = Modifier) {
    var teamIndex by rememberSaveable { mutableIntStateOf(0) }
    val team = stats.getOrNull(teamIndex) ?: stats.firstOrNull()
    // Tapping a name opens that player's own card.
    val loader = LocalPlayerLoader.current
    var player by remember { androidx.compose.runtime.mutableStateOf<com.scorecheck.app.data.PlayerStatRow?>(null) }
    // Each team's colour, readable on the dark card and distinct from the other's.
    val (awayColor, homeColor) = remember(game.away, game.home) {
        com.scorecheck.app.ui.components.TeamColors.matchup(game.away, game.home)
    } ?: (MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant)
    fun colorOf(t: TeamPlayerStats?) = if (t?.teamId == game.home.id) homeColor else awayColor
    val teamColor = colorOf(team)
    ElevatedCard(modifier, colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column {
            // Header: both teams and the score over a wash of their colours.
            Box(
                Modifier.fillMaxWidth().background(
                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                        listOf(awayColor.copy(alpha = 0.30f), androidx.compose.ui.graphics.Color.Transparent, homeColor.copy(alpha = 0.30f)),
                    ),
                ),
            ) {
                Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp)) {
                    Text(
                        "Player stats",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HeaderTeam(game.away, Modifier.weight(1f), alignEnd = false)
                        Text(
                            if (game.away.score == null && game.home.score == null) "vs" else "${game.away.score ?: 0}  –  ${game.home.score ?: 0}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        HeaderTeam(game.home, Modifier.weight(1f), alignEnd = true)
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd)) { Icon(Icons.Filled.Close, contentDescription = "Close") }
            }
            // Team tabs: logo and name, the selected one in its team's colour.
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                stats.forEachIndexed { i, t ->
                    val side = if (t.teamId == game.away.id) game.away else game.home
                    val c = colorOf(t)
                    val selected = team === t
                    Row(
                        Modifier.weight(1f).height(40.dp)
                            .background(if (selected) c.copy(alpha = 0.22f) else androidx.compose.ui.graphics.Color.Transparent, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                            .border(1.dp, if (selected) c else MaterialTheme.colorScheme.outline, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                            .clickable { teamIndex = i }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        com.scorecheck.app.ui.components.TeamLogo(side.logoUrl, 20.dp)
                        Text(
                            side.shortName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
            HorizontalDivider(color = teamColor.copy(alpha = 0.5f))
            LazyColumn(Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)) {
                items(team?.tables.orEmpty(), key = { "${team?.teamId}-${it.title}" }) { table ->
                    StatTable(table, teamColor, onRowClick = if (loader != null) { r -> if (r.athleteId != null) player = r } else null)
                }
            }
        }
    }
    val p = player
    if (p?.athleteId != null && loader != null) PlayerCardDialog(p.athleteId, p, loader) { player = null }
}

/** A team in the header: logo over its short name. */
@Composable
private fun HeaderTeam(team: com.scorecheck.app.data.TeamScore, modifier: Modifier, alignEnd: Boolean) {
    Column(modifier, horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        com.scorecheck.app.ui.components.TeamLogo(team.logoUrl, 40.dp)
        Text(
            team.shortName,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

private val ROW_HEIGHT = 28.dp
private val NAME_WIDTH = 160.dp

/** One category: names on the left; the stat columns (sized to fit) scroll sideways together. */
@Composable
internal fun StatTable(
    table: PlayerStatTable,
    accent: androidx.compose.ui.graphics.Color,
    onRowClick: ((com.scorecheck.app.data.PlayerStatRow) -> Unit)? = null,
    /** A small picture beside each name (headshots; opponents' logos in a game log). */
    photos: Boolean = true,
    nameWidth: androidx.compose.ui.unit.Dp = NAME_WIDTH,
    compact: Boolean = false,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelMedium
    val widths = remember(table) {
        table.labels.indices.map { c ->
            val longest = (listOf(table.labels[c]) + table.rows.mapNotNull { it.stats.getOrNull(c) }).maxOf {
                measurer.measure(it, style).size.width
            }
            with(density) { longest.toDp() } + 14.dp
        }
    }
    val scroll = rememberScrollState()
    val rowH = if (compact) 24.dp else ROW_HEIGHT
    Column(Modifier.padding(top = 14.dp)) {
        Row(Modifier.padding(start = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(3.dp).height(14.dp).background(accent, androidx.compose.foundation.shape.RoundedCornerShape(2.dp)))
            Text(table.title, style = MaterialTheme.typography.titleSmall, color = accent, modifier = Modifier.padding(start = 8.dp))
        }
        Row {
            // Names, pinned.
            Column(Modifier.width(nameWidth)) {
                Box(Modifier.height(rowH))
                table.rows.forEachIndexed { i, r ->
                    Row(
                        Modifier.fillMaxWidth().height(rowH).then(
                            if (i % 2 == 0) Modifier.background(accent.copy(alpha = 0.07f)) else Modifier,
                        ).then(
                            if (onRowClick != null && r.athleteId != null) Modifier.clickable { onRowClick(r) } else Modifier,
                        ).padding(start = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // A small round headshot (or a blank circle while it loads / when there's none).
                        if (photos) {
                            Box(
                                Modifier.size(22.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(accent.copy(alpha = 0.18f)),
                            ) {
                                r.headshot?.let {
                                    coil3.compose.AsyncImage(it, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.matchParentSize())
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            r.name,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (r.starter) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (r.played) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        r.detail?.let {
                            Text(" $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }
            // Stats, scrolling sideways as one.
            Column(Modifier.weight(1f).horizontalScroll(scroll).padding(end = 12.dp)) {
                Row(Modifier.height(rowH), verticalAlignment = Alignment.CenterVertically) {
                    table.labels.forEachIndexed { c, label ->
                        Text(label, style = style, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.width(widths[c]))
                    }
                }
                table.rows.forEachIndexed { i, r ->
                    Row(
                        Modifier.height(rowH).then(
                            if (i % 2 == 0) Modifier.background(accent.copy(alpha = 0.07f)) else Modifier,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!r.played) {
                            Text("DNP", style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                                modifier = Modifier.width(widths.firstOrNull() ?: 40.dp), textAlign = TextAlign.End)
                        } else table.labels.indices.forEach { c ->
                            Text(r.stats.getOrNull(c) ?: "", style = style, color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.width(widths[c]))
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Player card

/** A player's own card, from their ESPN page; swiped away from its header like the rest. */
@Composable
fun PlayerCardDialog(
    athleteId: String,
    /** What the stats card already knows (name, headshot), shown while the page loads. */
    fallback: com.scorecheck.app.data.PlayerStatRow,
    loader: suspend (String) -> com.scorecheck.app.data.PlayerProfile,
    onDismiss: () -> Unit,
) {
    val result by androidx.compose.runtime.produceState<Result<com.scorecheck.app.data.PlayerProfile>?>(null, athleteId) {
        value = runCatching { loader(athleteId) }
    }
    SwipeAwayCardDialog(onDismiss = onDismiss, dragZone = 120.dp, maxCardWidth = 330.dp, maxHeightFraction = 0.7f, blurBehind = true) { dismiss, modifier ->
        PlayerCard(result, fallback, dismiss, modifier)
    }
}

@Composable
fun PlayerCard(
    result: Result<com.scorecheck.app.data.PlayerProfile>?,
    fallback: com.scorecheck.app.data.PlayerStatRow,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = result?.getOrNull()
    val color = remember(profile?.teamColor, profile?.teamAltColor) {
        com.scorecheck.app.ui.components.TeamColors.candidates(profile?.teamColor, profile?.teamAltColor).firstOrNull()
    } ?: MaterialTheme.colorScheme.onSurfaceVariant
    ElevatedCard(modifier, colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 12.dp)) {
            item {
                // Header: photo with the team badge beside the name, on the team's colour.
                Box(
                    Modifier.fillMaxWidth().background(
                        androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(color.copy(alpha = 0.45f), androidx.compose.ui.graphics.Color.Transparent)),
                    ),
                ) {
                    profile?.teamLogo?.let {
                        com.scorecheck.app.ui.components.TeamLogo(it, 72.dp, Modifier.align(Alignment.CenterEnd).padding(end = 10.dp).alpha(0.18f))
                    }
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 36.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            Box(
                                Modifier.size(60.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(color.copy(alpha = 0.25f))
                                    .border(1.5.dp, color, androidx.compose.foundation.shape.CircleShape),
                            ) {
                                (profile?.headshot ?: fallback.headshot)?.let {
                                    coil3.compose.AsyncImage(it, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.matchParentSize())
                                }
                            }
                            profile?.teamLogo?.let {
                                Box(
                                    Modifier.align(Alignment.BottomEnd).size(22.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(3.dp),
                                ) { com.scorecheck.app.ui.components.TeamLogo(it, 16.dp) }
                            }
                        }
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(
                                profile?.name ?: fallback.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                listOfNotNull(profile?.subtitle?.ifBlank { null } ?: fallback.detail, profile?.teamName).joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                        }
                    }
                    IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).size(36.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                    }
                }
            }
            when {
                result == null -> item {
                    Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.CircularProgressIndicator(color = color, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                    }
                }
                profile == null -> item {
                    Text(
                        "Couldn't load this player's page.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        textAlign = TextAlign.Center,
                    )
                }
                else -> {
                    // Headline numbers: small tiles in the team's colour.
                    if (profile.headline.isNotEmpty()) item {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            profile.headline.forEach { (label, value) ->
                                Column(
                                    Modifier.weight(1f).background(color.copy(alpha = 0.14f), androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).padding(vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    // Bio: two columns, label over value.
                    if (profile.bio.isNotEmpty()) item {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            profile.bio.chunked(2).forEach { pair ->
                                Row(Modifier.fillMaxWidth()) {
                                    pair.forEach { (k, v) ->
                                        Column(Modifier.weight(1f)) {
                                            Text(k, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(v, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    if (pair.size == 1) Box(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    profile.seasonStats?.let { t -> item { StatTable(t, color, photos = false, nameWidth = 116.dp, compact = true) } }
                    profile.recentGames?.let { t -> item { StatTable(t, color, nameWidth = 128.dp, compact = true) } }
                }
            }
        }
    }
}
