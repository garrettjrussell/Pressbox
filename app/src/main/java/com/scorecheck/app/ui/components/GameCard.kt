package com.scorecheck.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsFootball
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.scorecheck.app.ui.components.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.GameState
import com.scorecheck.app.data.TeamScore
import com.scorecheck.app.ui.theme.LocalGameColors
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val kickoffTime = DateTimeFormatter.ofPattern("h:mm a")
private val kickoffDay = DateTimeFormatter.ofPattern("EEE M/d")

/** Compact two-line scoreboard row: teams and scores on the left, status on the right. */
@Composable
fun GameCard(game: Game, favoriteIds: Set<String>, onClick: () -> Unit, modifier: Modifier = Modifier, showField: Boolean = true) {
    val container = gameContainerColor(game)
    ElevatedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = container),
    ) {
        CardRow(game, favoriteIds, showField)
    }
}

@Composable
private fun CardRow(game: Game, favoriteIds: Set<String>, showField: Boolean) {
    Row(
        Modifier
            .height(IntrinsicSize.Min)
            .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            // The Upset tag and "Divisional" / "Conference" sit between the two teams, just left of
            // the scores (Upset above the label when there are both), so they add no height. The
            // names leave room for them.
            val matchup = LocalMatchupLabels.current[game.id]
            val upsetLevel = LocalUpsetLevels.current[game.id]
            val measurer = androidx.compose.ui.text.rememberTextMeasurer()
            val density = androidx.compose.ui.platform.LocalDensity.current
            val labelStyle = MaterialTheme.typography.labelSmall
            val scoreStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            val labelW = maxOf(
                matchup?.let { with(density) { measurer.measure(caps(it), labelStyle).size.width.toDp() } } ?: 0.dp,
                // The Upset pill: bolt, gap, word, padding.
                if (upsetLevel != null) with(density) { measurer.measure(caps("Upset"), labelStyle.copy(fontWeight = FontWeight.Bold)).size.width.toDp() } + 24.dp else 0.dp,
            )
            val middle = matchup != null || upsetLevel != null
            val scoreW = listOfNotNull(game.away.score, game.home.score).maxOfOrNull {
                with(density) { measurer.measure(it, scoreStyle).size.width.toDp() }
            } ?: 0.dp
            Box {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    TeamLine(game.away, game, game.away.id in favoriteIds, reserve = if (middle) labelW + 6.dp else 0.dp)
                    TeamLine(game.home, game, game.home.id in favoriteIds, reserve = if (middle) labelW + 6.dp else 0.dp)
                }
                if (middle) {
                    Column(
                        Modifier.align(Alignment.CenterEnd).padding(end = scoreW + if (scoreW > 0.dp) 8.dp else 0.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (upsetLevel != null) UpsetTag(level = upsetLevel)
                        if (matchup != null) MatchupLabel(matchup)
                    }
                }
            }
            // Live football: a mini field under the teams only, lined up with their names
            // (past the logos) and ending before the status column.
            game.field?.takeIf { showField }?.let { MiniFieldCast(game, it, Modifier.padding(start = 28.dp, end = 2.dp)) }
        }
        VerticalDivider(
            Modifier.fillMaxHeight().padding(horizontal = 8.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        StatusColumn(game, showField, Modifier.width(84.dp))
    }
}


/** Card background by game state: blue when live, dark grey when final, lighter grey before. */
@Composable
internal fun gameContainerColor(game: Game): Color {
    val gameColors = LocalGameColors.current
    return when (game.state) {
        GameState.LIVE -> gameColors.liveContainer
        GameState.FINAL -> gameColors.finalContainer
        else -> gameColors.preContainer
    }
}

@Composable
private fun TeamLine(team: TeamScore, game: Game, isFavorite: Boolean, reserve: androidx.compose.ui.unit.Dp = 0.dp) {
    // In a final, dim the losing side so the winner stands out.
    val dimmed = game.state == GameState.FINAL && !team.isWinner
    val won = game.state == GameState.FINAL && team.isWinner
    // Finished games: the winner (name and score) in bold amber, the loser dimmed.
    val color = when {
        won -> LocalGameColors.current.winnerText
        dimmed -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TeamLogo(team.logoUrl, 20.dp)
        Spacer(Modifier.width(8.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            team.rank?.let {
                Text(
                    "$it",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
            Text(
                team.shortName,
                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 20.sp),
                fontWeight = when {
                    won -> FontWeight.Bold
                    dimmed -> FontWeight.Normal
                    else -> FontWeight.SemiBold
                },
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            team.record?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
            if (isFavorite) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = "Favorite",
                    modifier = Modifier.padding(start = 4.dp).size(12.dp),
                    tint = MaterialTheme.colorScheme.tertiary,
                )
            }
            if (team.hasPossession) {
                Icon(
                    Icons.Filled.SportsFootball,
                    contentDescription = "Has possession",
                    modifier = Modifier.padding(start = 4.dp).size(12.dp),
                    tint = LocalGameColors.current.liveText,          // same green as the live clock
                )
            }
        }
        Spacer(Modifier.width(8.dp + reserve))
        team.score?.let {
            Text(
                it,
                style = MaterialTheme.typography.titleMedium.copy(lineHeight = 20.sp),
                fontWeight = when {
                    won -> FontWeight.Bold
                    dimmed -> FontWeight.Normal
                    else -> FontWeight.Bold
                },
                color = color,
            )
        }
    }
}

@Composable
private fun StatusColumn(game: Game, showField: Boolean, modifier: Modifier = Modifier) {
    val zoned = game.startTime?.atZone(ZoneId.systemDefault())
    val (primary, secondary) = when (game.state) {
        // With a mini field showing the ball's spot, just the down and distance ("2nd & 7").
        GameState.LIVE -> game.statusDetail to ((if (showField) game.field?.downText else null) ?: game.situation ?: game.broadcast)
        GameState.FINAL -> game.statusDetail to null
        // Upcoming: time on top, then the date, then TV (third line below).
        GameState.PRE -> (zoned?.format(kickoffTime) ?: game.statusDetail) to zoned?.format(kickoffDay)
        GameState.POSTPONED -> game.statusDetail to null
    }
    // Upcoming: time, date, then the spread ("TB −3.5"), or the TV channel when there are no odds.
    val tertiary = if (game.state == GameState.PRE) spreadText(game) ?: game.broadcast else null
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        // The heartbeat on top, always with its word (resting is a wordless flatline). The Upset tag
        // lives beside the scores, so every card keeps the same height.
        val excite = LocalExcitement.current[game.id]
        if (excite != null) {
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(
                Modifier.padding(bottom = 1.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp),
            ) {
                ExciteTag(excite)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (game.state == GameState.LIVE) {
                LiveDot()
                Spacer(Modifier.width(4.dp))
            }
            Text(
                primary,
                style = MaterialTheme.typography.labelLarge.copy(lineHeight = 17.sp),
                fontWeight = if (game.state == GameState.LIVE) FontWeight.Bold else FontWeight.Medium,
                color = when (game.state) {
                    GameState.LIVE -> LocalGameColors.current.liveText
                    GameState.POSTPONED -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
                },
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        secondary?.let {
            // One line: "3rd & 2 at IOWA 34" when it fits, else the team cut to two letters
            // ("3rd & 2 at IO 34"), then tighter still ("3rd&2 IO 34").
            val style = MaterialTheme.typography.labelSmall.copy(lineHeight = 13.sp)
            val measurer = androidx.compose.ui.text.rememberTextMeasurer()
            val density = androidx.compose.ui.platform.LocalDensity.current
            val maxPx = with(density) { 84.dp.roundToPx() }
            val raw = caps(it)
            val text = androidx.compose.runtime.remember(raw, style, maxPx) { fitSituation(raw) { s -> measurer.measure(s, style).size.width <= maxPx } }
            Text(
                text,
                style = style,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        tertiary?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun LiveDot(modifier: Modifier = Modifier) {
    val pulseState = rememberInfiniteTransition(label = "live").animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "pulse",
    )
    val pulse = { pulseState.value }
    Box(
        modifier
            .size(6.dp)
            // Read the animated value in the draw phase (graphicsLayer lambda), not in composition,
            // so the pulse doesn't recompose the card on every frame.
            .graphicsLayer { alpha = pulse() }
            .clip(CircleShape)
            .background(LocalGameColors.current.liveText),
    )
}

/** "TB −3.5" (or "Pick'em"), optionally with " · O/U 43.5". */
internal fun spreadText(game: Game, withTotal: Boolean = false): String? {
    val spread = game.spread ?: return null
    val fav = listOf(game.away, game.home).firstOrNull { it.id == game.oddsFavoriteId }
    val line = if (spread == "PK") "Pick'em" else "${fav?.abbreviation ?: ""} ${spread.replace("-", "−")}".trim()
    return if (withTotal && game.overUnder != null) "$line · O/U ${game.overUnder}" else line
}

/** The first version of a down-and-distance line that [fits]: as is, team cut to two letters, then squeezed. */
internal fun fitSituation(text: String, fits: (String) -> Boolean): String {
    if (fits(text)) return text
    val m = Regex("""^(.*) at ([A-Za-z&.]+) (\d+)$""").find(text) ?: return text
    val (down, team, yard) = m.destructured
    val short = "$down at ${team.take(2)} $yard"
    if (fits(short)) return short
    return "${down.replace(" & ", "&")} ${team.take(2)} $yard"
}
