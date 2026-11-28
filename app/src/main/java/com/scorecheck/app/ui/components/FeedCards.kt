package com.scorecheck.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewStream
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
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
        FeedView.PLAIN -> Icons.Outlined.ViewStream
        FeedView.GRID -> Icons.Outlined.GridView
    }

/** Grid view packs as many ~104dp columns as fit (3 on most phones, more in landscape/tablets). */
val FeedView.columns: GridCells
    get() = if (this == FeedView.GRID) GridCells.Adaptive(104.dp) else GridCells.Fixed(1)

/** Draws a game in the chosen feed layout. */
@Composable
fun FeedGameCard(game: Game, view: FeedView, favoriteIds: Set<String>, onClick: () -> Unit) {
    when (view) {
        FeedView.STANDARD -> GameCard(game, favoriteIds, onClick)
        FeedView.PLAIN -> GameCard(game, favoriteIds, onClick, showField = false)
        FeedView.GRID -> GridGameCard(game, favoriteIds, onClick)
    }
}

private val kickoffDateTime = DateTimeFormatter.ofPattern("M/d · h:mm a")

/** Short status text: clock while live, "Final", or local kickoff time. */
private fun Game.shortStatus(): String = when (state) {
    GameState.PRE -> startTime?.atZone(ZoneId.systemDefault())?.format(kickoffDateTime) ?: statusDetail
    else -> statusDetail
}

@Composable
private fun statusColor(game: Game): Color = when (game.state) {
    GameState.LIVE -> com.scorecheck.app.ui.theme.LocalGameColors.current.liveText
    GameState.POSTPONED -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurface
}

private fun TeamScore.isDimmed(game: Game) = game.state == GameState.FINAL && !isWinner

@Composable
private fun teamColor(team: TeamScore, game: Game): Color = when {
    game.state == GameState.FINAL && team.isWinner -> com.scorecheck.app.ui.theme.LocalGameColors.current.winnerText
    team.isDimmed(game) -> MaterialTheme.colorScheme.onSurfaceVariant
    else -> MaterialTheme.colorScheme.onSurface
}

@Composable
private fun FeedCard(game: Game, onClick: () -> Unit, content: @Composable () -> Unit) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().cardEdge(),
        colors = CardDefaults.elevatedCardColors(containerColor = gameContainerColor(game)),
    ) { LiveLamp(game, content) }
}

// ---------------------------------------------------------------- Grid

/** Small tile for the multi-column grid: status on top, then abbreviation + score per team. */
@Composable
fun GridGameCard(game: Game, favoriteIds: Set<String>, onClick: () -> Unit) {
    FeedCard(game, onClick) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    if (game.state == GameState.LIVE) {
                        LiveDot()
                        Spacer(Modifier.width(3.dp))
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
                // Favorite marker lives up here so team abbreviations keep their room.
                if (game.involvesAny(favoriteIds)) {
                    Icon(Icons.Filled.Star, "Favorite team playing", Modifier.padding(start = 2.dp).size(10.dp), tint = MaterialTheme.colorScheme.tertiary)
                }
            }
            Spacer(Modifier.height(2.dp))
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                GridTeamLine(game.away, game)
                GridTeamLine(game.home, game)
            }
        }
    }
}

@Composable
private fun GridTeamLine(team: TeamScore, game: Game) {
    // Minimum height so tiles for upcoming games (no scores yet) line up; grows with larger font sizes.
    Row(Modifier.heightIn(min = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        TeamLogo(team.logoUrl, 14.dp)
        Spacer(Modifier.width(3.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            team.rank?.let {
                Text(
                    "$it",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 2.dp),
                )
            }
            Text(
                team.abbreviation.ifBlank { team.shortName },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (game.state == GameState.FINAL) FontWeight.Normal else FontWeight.SemiBold,
                color = teamColor(team, game),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        Spacer(Modifier.width(2.dp))
        team.score?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (game.state == GameState.FINAL) FontWeight.Normal else FontWeight.Bold,
                color = teamColor(team, game),
            )
        }
    }
}
