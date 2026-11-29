package com.scorecheck.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import com.scorecheck.app.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.scorecheck.app.data.BettingOdds
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.GameState
import com.scorecheck.app.data.OddsLine
import com.scorecheck.app.data.Predictions
import com.scorecheck.app.data.TeamScore
import com.scorecheck.app.ui.components.TeamColors
import com.scorecheck.app.ui.components.TeamLogo
import java.util.Locale

private fun TeamScore.abbr() = abbreviation.ifBlank { shortName }

/** Spread, total and moneyline for each team, then where the lines opened. */
@Composable
internal fun BettingOddsTable(odds: BettingOdds, game: Game) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (odds.live) "Live odds" else "", Modifier.weight(1.3f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            listOf("Spread", "Total", "Moneyline").forEach {
                Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = muted, textAlign = TextAlign.Center)
            }
        }
        OddsRow(game.away, odds.awaySpread, odds.over, odds.awayMoneyline)
        OddsRow(game.home, odds.homeSpread, odds.under, odds.homeMoneyline)
        val opened = listOfNotNull(
            openSpread(odds, game),
            odds.openTotal?.let { "O/U $it" },
            if (odds.openAwayMoneyline != null && odds.openHomeMoneyline != null)
                "ML ${odds.openAwayMoneyline}/${odds.openHomeMoneyline}" else null,
        )
        if (opened.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Opened  ·  " + opened.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall, color = muted)
        }
        odds.provider?.let { Text("Odds by $it", style = MaterialTheme.typography.labelSmall, color = muted) }
    }
}

/** "OSU -9.5": the favourite and its opening spread. */
private fun openSpread(odds: BettingOdds, game: Game): String? {
    val home = odds.openHomeSpread ?: return null
    return if (home.startsWith("-")) "${game.home.abbr()} $home"
    else odds.openAwaySpread?.let { "${game.away.abbr()} $it" } ?: "${game.home.abbr()} $home"
}

@Composable
private fun OddsRow(team: TeamScore, spread: OddsLine?, total: OddsLine?, moneyline: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1.3f), verticalAlignment = Alignment.CenterVertically) {
            TeamLogo(team.logoUrl, 20.dp)
            Spacer(Modifier.width(6.dp))
            Text(team.abbr(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        OddsCell(spread?.line, spread?.odds, Modifier.weight(1f))
        OddsCell(total?.line, total?.odds, Modifier.weight(1f))
        OddsCell(moneyline, null, Modifier.weight(1f))
    }
}

@Composable
private fun OddsCell(main: String?, price: String?, modifier: Modifier) {
    Column(
        modifier
            .padding(horizontal = 3.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(main ?: "–", style = MaterialTheme.typography.labelLarge, maxLines = 1)
        price?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
    }
}

/** ESPN's matchup predictor, win probability (with its swings during the game) and ATS records. */
@Composable
internal fun PredictionsPanel(p: Predictions, game: Game) {
    val colors = remember(game.away, game.home) { TeamColors.matchup(game.away, game.home) }
    val awayColor = colors?.first ?: MaterialTheme.colorScheme.primary
    val homeColor = colors?.second ?: MaterialTheme.colorScheme.tertiary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val history = p.winProbability
    val inGame = game.state != GameState.PRE && history.size > 2
    Column(verticalArrangement = Arrangement.spacedBy(if (inGame) 8.dp else 10.dp)) {
        // Live (or finished) games lead with the in-game win probability; the pregame forecasts
        // follow underneath in a smaller style. Before kickoff they're the main event, full size.
        if (inGame) {
            val now = history.last()
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (game.state == GameState.LIVE) "Live win probability" else "Win probability during the game",
                        Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = muted,
                    )
                    if (game.state == GameState.LIVE) {
                        val leader = if (now >= 50f) game.home else game.away
                        Text(
                            "${leader.abbr()} ${pct(if (now >= 50f) now else 100f - now)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (now >= 50f) homeColor else awayColor,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                WinProbabilityChart(history, awayColor, homeColor, game)
            }
        }
        if (p.matchupAway != null && p.matchupHome != null) {
            ChanceBar("Matchup predictor", game, p.matchupAway, p.matchupHome, awayColor, homeColor, small = inGame)
        }
        p.pregameHome?.let { home ->
            ChanceBar("Pregame win %", game, 100f - home, home, awayColor, homeColor, small = inGame)
        }
        if (p.atsAway != null || p.atsHome != null) {
            Text(
                "Against the spread  ·  " + listOfNotNull(
                    p.atsAway?.let { "${game.away.abbr()} $it" },
                    p.atsHome?.let { "${game.home.abbr()} $it" },
                ).joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
        }
    }
}

@Composable
private fun ChanceBar(
    title: String,
    game: Game,
    away: Float,
    home: Float,
    awayColor: Color,
    homeColor: Color,
    small: Boolean = false,
) {
    val numbers = if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge
    val barHeight = if (small) 3.dp else 6.dp
    // Small (pregame, under a live chart): muted colours so the live numbers stand out.
    val a = if (small) awayColor.copy(alpha = 0.75f) else awayColor
    val h = if (small) homeColor.copy(alpha = 0.75f) else homeColor
    Column {
        // One line: away chance, what it is, home chance; then the bar.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${game.away.abbr()} ${pct(away)}", style = numbers, color = a)
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1)
            Text("${pct(home)} ${game.home.abbr()}", style = numbers, color = h)
        }
        Spacer(Modifier.height(if (small) 2.dp else 4.dp))
        val share = (away / (away + home)).coerceIn(0.02f, 0.98f)
        Row(Modifier.fillMaxWidth().height(barHeight), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(Modifier.weight(share).height(barHeight).clip(CircleShape).background(a))
            Box(Modifier.weight(1f - share).height(barHeight).clip(CircleShape).background(h))
        }
    }
}

/** Home win chance after each play: above the middle line favours home, below favours away. */
@Composable
private fun WinProbabilityChart(history: List<Float>, awayColor: Color, homeColor: Color, game: Game) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.weight(1f).height(48.dp)) {
            val mid = size.height / 2
            drawLine(grid, Offset(0f, mid), Offset(size.width, mid), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
            if (history.size < 2) return@Canvas
            val step = size.width / (history.size - 1)
            fun y(v: Float) = size.height * (1f - v / 100f)
            val line = Path().apply {
                history.forEachIndexed { i, v -> if (i == 0) moveTo(0f, y(v)) else lineTo(i * step, y(v)) }
            }
            // Shade each side of the middle line in the team it favours.
            val area = Path().apply { addPath(line); lineTo(size.width, mid); lineTo(0f, mid); close() }
            clipRect(bottom = mid) { drawPath(area, homeColor.copy(alpha = 0.25f)) }
            clipRect(top = mid) { drawPath(area, awayColor.copy(alpha = 0.25f)) }
            clipRect(bottom = mid) { drawPath(line, homeColor, style = Stroke(2.dp.toPx())) }
            clipRect(top = mid) { drawPath(line, awayColor, style = Stroke(2.dp.toPx())) }
        }
        Spacer(Modifier.width(6.dp))
        Column(Modifier.height(48.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(game.home.abbr(), style = MaterialTheme.typography.labelSmall, color = homeColor)
            Text(game.away.abbr(), style = MaterialTheme.typography.labelSmall, color = awayColor)
        }
    }
}

private fun pct(v: Float) = String.format(Locale.US, "%.1f%%", v)
