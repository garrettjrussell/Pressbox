package com.scorecheck.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.scorecheck.app.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.scorecheck.app.data.GameState
import com.scorecheck.app.data.ScheduleGame
import com.scorecheck.app.ui.ScheduleUiState
import com.scorecheck.app.ui.components.TeamLogo
import com.scorecheck.app.ui.theme.LocalGameColors
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WinGreen = Color(0xFF6EE7A0)
private val LossRed = Color(0xFFFF6B6B)
private val dayFormat = DateTimeFormatter.ofPattern("EEE M/d", Locale.US)
private val timeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

/**
 * A small, tight pop-up with a team's schedule: results so far, then upcoming games.
 * Opens scrolled to the game in progress (or the next one); [currentGameId] is highlighted.
 */
@Composable
fun TeamScheduleDialog(state: ScheduleUiState, currentGameId: String?, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) { TeamScheduleCard(state, currentGameId, onDismiss) }
}

@Composable
internal fun TeamScheduleCard(state: ScheduleUiState, currentGameId: String?, onDismiss: () -> Unit) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.widthIn(max = 340.dp).heightIn(max = 460.dp),
        ) {
            Row(Modifier.padding(start = 14.dp, end = 2.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                TeamLogo(state.team.logoUrl, 26.dp)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        state.schedule?.teamName ?: state.team.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    (state.schedule?.record ?: state.team.record)?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Close schedule", modifier = Modifier.size(18.dp))
                }
            }
            HorizontalDivider(Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
            val schedule = state.schedule
            when {
                schedule != null -> {
                    val list = rememberLazyListState()
                    LaunchedEffect(schedule) { list.scrollToItem((schedule.focusIndex - 2).coerceAtLeast(0)) }
                    LazyColumn(state = list, contentPadding = PaddingValues(vertical = 4.dp)) {
                        itemsIndexed(schedule.games, key = { _, g -> g.id }) { i, g ->
                            // A small heading where the postseason (or other part) starts.
                            if (g.seasonPart != null && schedule.games.getOrNull(i - 1)?.seasonPart != g.seasonPart) {
                                Text(
                                    g.seasonPart,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 14.dp, top = 6.dp, bottom = 2.dp),
                                )
                            }
                            ScheduleRow(g, highlighted = g.id == currentGameId)
                        }
                    }
                }
                state.loading -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                }
                else -> Text(
                    state.error ?: "Schedule unavailable",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
}

@Composable
private fun ScheduleRow(g: ScheduleGame, highlighted: Boolean) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val local = g.date?.atZone(ZoneId.systemDefault())
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .then(if (highlighted) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) else Modifier)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(local?.format(dayFormat) ?: "TBD", Modifier.width(58.dp), style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1)
        Text(if (g.isHome) "vs" else "@", Modifier.width(16.dp), style = MaterialTheme.typography.labelSmall, color = muted)
        TeamLogo(g.opponentLogo, 16.dp)
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            g.opponentRank?.let { Text("$it ", style = MaterialTheme.typography.labelSmall, color = muted) }
            Text(g.opponent, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        ScheduleResult(g, local?.format(timeFormat))
    }
}

@Composable
private fun ScheduleResult(g: ScheduleGame, time: String?) {
    val style = MaterialTheme.typography.labelMedium
    when (g.state) {
        GameState.FINAL -> Row(verticalAlignment = Alignment.CenterVertically) {
            val (letter, color) = when (g.won) {
                true -> "W" to WinGreen
                false -> "L" to LossRed
                null -> "T" to MaterialTheme.colorScheme.onSurfaceVariant
            }
            Text(letter, style = style, fontWeight = FontWeight.Bold, color = color)
            Spacer(Modifier.width(4.dp))
            Text("${g.teamScore ?: "-"}–${g.opponentScore ?: "-"}", style = style)
            // "OT" and the like.
            g.statusDetail.substringAfter("/", "").takeIf { it.isNotBlank() }?.let {
                Text(" $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        GameState.LIVE -> Text(
            // The schedule feed often has no score mid-game; then just the clock.
            listOfNotNull(
                if (g.teamScore != null && g.opponentScore != null) "${g.teamScore}–${g.opponentScore}" else null,
                g.statusDetail,
            ).joinToString("  "),
            style = style,
            color = LocalGameColors.current.liveText,
            maxLines = 1,
        )
        GameState.PRE -> Text(time ?: g.statusDetail, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        GameState.POSTPONED -> Text(g.statusDetail, style = style, color = MaterialTheme.colorScheme.error, maxLines = 1)
    }
}
