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
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewStream
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.scorecheck.app.ui.components.Text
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
        FeedView.GRID -> Icons.Outlined.Apps
        FeedView.GRID_LARGE -> Icons.Outlined.GridView
    }

/** Grid view packs as many ~104dp columns as fit (3 on most phones, more in landscape/tablets). */
val FeedView.columns: GridCells
    get() = when (this) {
        FeedView.GRID -> GridCells.Adaptive(104.dp)
        FeedView.GRID_LARGE -> GridCells.Adaptive(160.dp)         // two columns on a phone
        else -> GridCells.Fixed(1)
    }

/** Draws a game in the chosen feed layout. */
@Composable
fun FeedGameCard(game: Game, view: FeedView, favoriteIds: Set<String>, onClick: () -> Unit) {
    when (view) {
        FeedView.STANDARD -> GameCard(game, favoriteIds, onClick)
        FeedView.PLAIN -> GameCard(game, favoriteIds, onClick, showField = false)
        FeedView.GRID -> GridGameCard(game, favoriteIds, onClick)
        FeedView.GRID_LARGE -> GridGameCard(game, favoriteIds, onClick, large = true)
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

/** Finished games: winners in bold, everyone else at normal weight. */
@Composable
private fun finalWeight(team: TeamScore, game: Game, otherwise: FontWeight): FontWeight = when {
    game.state != GameState.FINAL -> otherwise
    team.isWinner -> FontWeight.Bold
    else -> FontWeight.Normal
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
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = gameContainerColor(game)),
    ) { content() }
}

// ---------------------------------------------------------------- Grid

/** Small tile for the multi-column grid: status on top, then abbreviation + score per team. */
@Composable
fun GridGameCard(game: Game, favoriteIds: Set<String>, onClick: () -> Unit, large: Boolean = false) {
    FeedCard(game, onClick) {
        Column(if (large) Modifier.padding(horizontal = 10.dp, vertical = 8.dp) else Modifier.padding(horizontal = 6.dp, vertical = 5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    LocalExcitement.current[game.id]?.takeIf { it != com.scorecheck.app.data.ExciteLevel.RESTING }?.let { level ->
                        Heartbeat(level, width = 16.dp, height = 10.dp)
                        Spacer(Modifier.width(2.dp))
                    }
                    val upsetLevel = LocalUpsetLevels.current[game.id]
                    val upset = upsetLevel != null
                    if (upset && game.state != GameState.FINAL) {
                        UpsetTag(compact = true, level = upsetLevel)
                        Spacer(Modifier.width(2.dp))
                    }
                    if (game.state == GameState.LIVE) {
                        LiveDot()
                        Spacer(Modifier.width(if (large) 5.dp else 3.dp))
                    }
                    Text(
                        game.shortStatus(),
                        style = if (large) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor(game),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    // Finished upsets spell it out next to Final.
                    if (upset && game.state == GameState.FINAL) {
                        Spacer(Modifier.width(if (large) 6.dp else 4.dp))
                        UpsetTag(compact = true)
                        Text(
                            "Upset",
                            style = if (large) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = UpsetRed,
                            maxLines = 1,
                        )
                    }
                }
                // Favorite marker lives up here so team abbreviations keep their room.
                if (game.involvesAny(favoriteIds)) {
                    Icon(Icons.Filled.Star, "Favorite team playing", Modifier.padding(start = 2.dp).size(if (large) 12.dp else 10.dp), tint = MaterialTheme.colorScheme.tertiary)
                }
            }
            Spacer(Modifier.height(if (large) 6.dp else 2.dp))
            Column(verticalArrangement = Arrangement.spacedBy(if (large) 4.dp else 1.dp)) {
                GridTeamLine(game.away, game, large)
                GridTeamLine(game.home, game, large)
            }
            LocalMatchupLabels.current[game.id]?.let { MatchupLabel(it, Modifier.padding(top = if (large) 4.dp else 1.dp)) }
        }
    }
}

@Composable
private fun GridTeamLine(team: TeamScore, game: Game, large: Boolean = false) {
    // Minimum height so tiles for upcoming games (no scores yet) line up; grows with larger font sizes.
    Row(Modifier.heightIn(min = if (large) 28.dp else 20.dp), verticalAlignment = Alignment.CenterVertically) {
        TeamLogo(team.logoUrl, if (large) 24.dp else 14.dp)
        Spacer(Modifier.width(if (large) 8.dp else 3.dp))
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
                // The large grid has room for the short name ("Ohio State"), the small one only for "OSU".
                if (large) team.shortName else team.abbreviation.ifBlank { team.shortName },
                style = if (large) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelMedium,
                fontWeight = finalWeight(team, game, FontWeight.SemiBold),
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
                style = if (large) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                fontWeight = finalWeight(team, game, FontWeight.Bold),
                color = teamColor(team, game),
            )
        }
    }
}
