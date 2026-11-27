package com.scorecheck.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsFootball
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.scorecheck.app.data.FeedView
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.GameState
import com.scorecheck.app.data.TeamScore
import java.time.ZoneId
import java.time.format.DateTimeFormatter

val FeedView.icon: ImageVector
    get() = when (this) {
        FeedView.STANDARD -> Icons.Outlined.ViewAgenda
        FeedView.DETAILED -> Icons.Outlined.ViewDay
        FeedView.SCORES_ONLY -> Icons.Outlined.ViewHeadline
        FeedView.GRID -> Icons.Outlined.GridView
    }

/** Grid view packs as many ~150dp columns as fit (2 on most phones, more in landscape/tablets). */
val FeedView.columns: GridCells
    get() = if (this == FeedView.GRID) GridCells.Adaptive(150.dp) else GridCells.Fixed(1)

/** Draws a game in the chosen feed layout. */
@Composable
fun FeedGameCard(game: Game, view: FeedView, favoriteIds: Set<String>, onClick: () -> Unit) {
    when (view) {
        FeedView.STANDARD -> GameCard(game, favoriteIds, onClick)
        FeedView.DETAILED -> DetailedGameCard(game, favoriteIds, onClick)
        FeedView.SCORES_ONLY -> ScoresOnlyCard(game, onClick)
        FeedView.GRID -> GridGameCard(game, favoriteIds, onClick)
    }
}

private val kickoffTime = DateTimeFormatter.ofPattern("h:mm a")
private val kickoffDayTime = DateTimeFormatter.ofPattern("EEE, MMM d · h:mm a")

/** Short status text: clock while live, "Final", or local kickoff time. */
private fun Game.shortStatus(): String = when (state) {
    GameState.PRE -> startTime?.atZone(ZoneId.systemDefault())?.format(kickoffTime) ?: statusDetail
    else -> statusDetail
}

@Composable
private fun statusColor(game: Game): Color = when (game.state) {
    GameState.LIVE, GameState.POSTPONED -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurface
}

private fun TeamScore.isDimmed(game: Game) = game.state == GameState.FINAL && !isWinner

@Composable
private fun teamColor(team: TeamScore, game: Game): Color =
    if (team.isDimmed(game)) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface

@Composable
private fun FeedCard(game: Game, onClick: () -> Unit, content: @Composable () -> Unit) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = gameContainerColor(game)),
    ) { content() }
}

// ---------------------------------------------------------------- Detailed

/** Bigger card: large logos, full names, records, broadcast, venue, line score and live situation. */
@Composable
fun DetailedGameCard(game: Game, favoriteIds: Set<String>, onClick: () -> Unit) {
    FeedCard(game, onClick) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (game.state == GameState.LIVE) {
                    LiveDot()
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    when (game.state) {
                        GameState.PRE -> game.startTime?.atZone(ZoneId.systemDefault())?.format(kickoffDayTime) ?: game.statusDetail
                        else -> game.statusDetail
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor(game),
                )
                Spacer(Modifier.weight(1f))
                game.broadcast?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailedTeamRow(game.away, game, game.away.id in favoriteIds)
                DetailedTeamRow(game.home, game, game.home.id in favoriteIds)
            }
            if (game.away.lineScores.isNotEmpty() || game.home.lineScores.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                MiniLineScore(game)
            }
            val footer = listOfNotNull(game.situation, game.venue)
            if (footer.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                footer.forEach {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailedTeamRow(team: TeamScore, game: Game, isFavorite: Boolean) {
    val dimmed = team.isDimmed(game)
    Row(verticalAlignment = Alignment.CenterVertically) {
        AsyncImage(model = team.logoUrl, contentDescription = null, modifier = Modifier.size(36.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                team.rank?.let {
                    Text("$it ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    team.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (dimmed) FontWeight.Normal else FontWeight.SemiBold,
                    color = teamColor(team, game),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isFavorite) {
                    Icon(Icons.Filled.Star, "Favorite", Modifier.padding(start = 4.dp).size(14.dp), tint = MaterialTheme.colorScheme.primary)
                }
                if (team.hasPossession) {
                    Icon(Icons.Filled.SportsFootball, "Has possession", Modifier.padding(start = 4.dp).size(14.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
            team.record?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        team.score?.let {
            Text(
                it,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = if (dimmed) FontWeight.Normal else FontWeight.Bold,
                color = teamColor(team, game),
            )
        }
    }
}

@Composable
private fun MiniLineScore(game: Game) {
    val periods = maxOf(game.away.lineScores.size, game.home.lineScores.size)
    fun label(i: Int) = if (i < 4) "Q${i + 1}" else if (periods == 5) "OT" else "${i - 3}OT"
    val cell = Modifier.width(30.dp)
    val small = MaterialTheme.typography.labelSmall
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row {
            Spacer(Modifier.weight(1f))
            repeat(periods) { Text(label(it), cell, style = small, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
        }
        listOf(game.away, game.home).forEach { team ->
            Row {
                Text(team.abbreviation.ifBlank { team.shortName }, Modifier.weight(1f), style = small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                repeat(periods) { i ->
                    Text(team.lineScores.getOrNull(i) ?: "", cell, style = small, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Scores only

/** Smallest list row: just team names, scores and status. No logos or records. */
@Composable
fun ScoresOnlyCard(game: Game, onClick: () -> Unit) {
    FeedCard(game, onClick) {
        Row(
            Modifier
                .height(IntrinsicSize.Min)
                .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                ScoreLine(game.away, game)
                ScoreLine(game.home, game)
            }
            VerticalDivider(Modifier.fillMaxHeight().padding(horizontal = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                game.shortStatus(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (game.state == GameState.LIVE) FontWeight.Bold else FontWeight.Medium,
                color = statusColor(game),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(72.dp),
            )
        }
    }
}

@Composable
private fun ScoreLine(team: TeamScore, game: Game) {
    val dimmed = team.isDimmed(game)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            listOfNotNull(team.rank?.toString(), team.shortName).joinToString(" "),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (dimmed) FontWeight.Normal else FontWeight.Medium,
            color = teamColor(team, game),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        team.score?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (dimmed) FontWeight.Normal else FontWeight.Bold,
                color = teamColor(team, game),
            )
        }
    }
}

// ---------------------------------------------------------------- Grid

/** Small tile for the multi-column grid: status on top, then abbreviation + score per team. */
@Composable
fun GridGameCard(game: Game, favoriteIds: Set<String>, onClick: () -> Unit) {
    FeedCard(game, onClick) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (game.state == GameState.LIVE) {
                    LiveDot()
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    game.shortStatus(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor(game),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GridTeamLine(game.away, game, game.away.id in favoriteIds)
                GridTeamLine(game.home, game, game.home.id in favoriteIds)
            }
        }
    }
}

@Composable
private fun GridTeamLine(team: TeamScore, game: Game, isFavorite: Boolean) {
    val dimmed = team.isDimmed(game)
    Row(verticalAlignment = Alignment.CenterVertically) {
        AsyncImage(model = team.logoUrl, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            team.rank?.let {
                Text("$it ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                team.abbreviation.ifBlank { team.shortName },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (dimmed) FontWeight.Normal else FontWeight.SemiBold,
                color = teamColor(team, game),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (isFavorite) {
                Icon(Icons.Filled.Star, "Favorite", Modifier.padding(start = 2.dp).size(10.dp), tint = MaterialTheme.colorScheme.primary)
            }
            if (team.hasPossession) {
                Icon(Icons.Filled.SportsFootball, "Has possession", Modifier.padding(start = 2.dp).size(10.dp), tint = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.width(4.dp))
        team.score?.let {
            Text(
                it,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (dimmed) FontWeight.Normal else FontWeight.Bold,
                color = teamColor(team, game),
            )
        }
    }
}
