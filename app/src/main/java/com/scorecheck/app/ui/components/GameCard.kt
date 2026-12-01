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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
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
            val boldLabel = labelStyle.copy(fontWeight = FontWeight.Bold)
            val allCaps = LocalAllCaps.current
            fun w(text: String, style: androidx.compose.ui.text.TextStyle) =
                with(density) { measurer.measure(if (allCaps) text.uppercase() else text, style).size.width.toDp() }
            val upsetW = if (upsetLevel != null) w("Upset", boldLabel) + 24.dp else 0.dp
            val raceFull = LocalRaceTags.current[game.id]?.takeIf { game.state == GameState.PRE || game.state == GameState.LIVE }
            val scoreW = listOfNotNull(game.away.score, game.home.score).maxOfOrNull { w(it, scoreStyle) } ?: 0.dp
            // Right-aligned against the score column, which is always at least two digits wide, so
            // the column ends in the same place on upcoming cards (no score yet) as on the rest.
            val scoreGap = maxOf(scoreW, w("00", scoreStyle)) + 8.dp
            // How wide each team line wants to be: logo, rank, name, record, star, football.
            val bodyLarge = MaterialTheme.typography.bodyLarge
            fun nameStyle(t: TeamScore) = bodyLarge.copy(fontWeight = when {
                game.state == GameState.FINAL && t.isWinner -> FontWeight.Bold
                game.state == GameState.FINAL -> FontWeight.Normal
                else -> FontWeight.SemiBold
            })
            fun lineW(t: TeamScore) = 28.dp + (t.rank?.let { w("$it", labelStyle) + 4.dp } ?: 0.dp) + w(t.shortName, nameStyle(t)) +
                (t.record?.let { w(it, labelStyle) + 6.dp } ?: 0.dp) + (if (t.id in favoriteIds) 16.dp else 0.dp) + (if (t.hasPossession) 16.dp else 0.dp)
            val namesW = maxOf(lineW(game.away), lineW(game.home))
            // The width the teams have: an estimate from the screen until the first layout measures it.
            val screenW = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
            var rowW by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(screenW - 32.dp - 16.dp - 84.dp - 17.dp) }
            Box(Modifier.fillMaxWidth().onSizeChanged { with(density) { rowW = it.width.toDp() } }) {
                // Room between the longest team line and the score slot.
                val free = rowW - namesW - 8.dp - scoreGap
                // Give way to the names: the full label and tag if they fit; else "Div race"; else
                // just the race tag (the division's name goes).
                fun widthOf(label: String?, race: String?) = maxOf(label?.let { w(it, labelStyle) } ?: 0.dp, upsetW, race?.let { w(it, boldLabel) + 12.dp } ?: 0.dp)
                val shortRace = raceFull?.replace("Division race", "Div race")
                val (matchupShown, raceText) = when {
                    widthOf(matchup, raceFull) <= free || (matchup == null && raceFull == null) -> matchup to raceFull
                    widthOf(matchup, shortRace) <= free -> matchup to shortRace
                    raceFull != null -> null to shortRace
                    else -> matchup to null
                }
                val contentW = widthOf(matchupShown, raceText)
                val middle = matchupShown != null || upsetLevel != null || raceText != null
                // Right-aligned beside the scores, as wide as its content (tags centred over the label).
                val colW = contentW
                val nameRoom = colW + 6.dp + (scoreGap - 8.dp - scoreW)
                Box {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        TeamLine(game.away, game, game.away.id in favoriteIds, reserve = if (middle) nameRoom else 0.dp)
                        TeamLine(game.home, game, game.home.id in favoriteIds, reserve = if (middle) nameRoom else 0.dp)
                    }
                    if (middle) {
                        Column(
                            Modifier.align(Alignment.CenterEnd).padding(end = scoreGap).width(colW),
                            horizontalAlignment = Alignment.End,   // everything right-aligned against the scores
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            if (upsetLevel != null) UpsetTag(level = upsetLevel)
                            if (matchupShown != null) MatchupLabel(matchupShown)
                            if (raceText != null) DivisionRaceTag(raceText)
                        }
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
        // No tag below Tense: half its space above the clock and half below, so the clock sits
        // centred and the card keeps the same height as one with a tag.
        val quiet = excite == com.scorecheck.app.data.ExciteLevel.RESTING
        if (quiet) Spacer(Modifier.height(8.dp))
        if (excite != null && !quiet) {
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
        if (quiet) Spacer(Modifier.height(8.dp))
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

