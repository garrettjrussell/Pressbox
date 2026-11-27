package com.scorecheck.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsFootball
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.scorecheck.app.data.Game
import com.scorecheck.app.data.GameState
import com.scorecheck.app.data.TeamScore
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val kickoffFormat = DateTimeFormatter.ofPattern("EEE h:mm a")

@Composable
fun GameCard(game: Game, modifier: Modifier = Modifier) {
    val live = game.state == GameState.LIVE
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        colors = if (live) {
            CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            CardDefaults.elevatedCardColors()
        },
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            StatusRow(game)
            Spacer(Modifier.size(8.dp))
            TeamRow(game.away, game)
            Spacer(Modifier.size(6.dp))
            TeamRow(game.home, game)
            val footer = listOfNotNull(game.situation, game.broadcast).joinToString("  ·  ")
            if (footer.isNotEmpty()) {
                HorizontalDivider(
                    Modifier.padding(top = 10.dp, bottom = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                Text(
                    footer,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StatusRow(game: Game) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        when (game.state) {
            GameState.LIVE -> LiveBadge()
            GameState.FINAL -> StatusChip("FINAL", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
            GameState.POSTPONED -> StatusChip(game.statusDetail.uppercase(), MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
            GameState.PRE -> {}
        }
        if (game.state != GameState.POSTPONED) {
            val text = when (game.state) {
                GameState.PRE -> game.startTime?.atZone(ZoneId.systemDefault())?.format(kickoffFormat) ?: game.statusDetail
                GameState.FINAL -> game.statusDetail.removePrefix("Final").removePrefix("/").trim()
                else -> game.statusDetail
            }
            if (text.isNotEmpty()) {
                if (game.state != GameState.PRE) Spacer(Modifier.width(8.dp))
                Text(
                    text,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        game.venue?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}

@Composable
private fun LiveBadge() {
    val pulse by rememberInfiniteTransition(label = "live").animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "pulse",
    )
    Surface(color = MaterialTheme.colorScheme.error, shape = MaterialTheme.shapes.small) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(6.dp)
                    .alpha(pulse)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onError),
            )
            Spacer(Modifier.width(6.dp))
            Text("LIVE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onError, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StatusChip(text: String, container: androidx.compose.ui.graphics.Color, content: androidx.compose.ui.graphics.Color) {
    Surface(color = container, shape = MaterialTheme.shapes.small) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = content,
        )
    }
}

@Composable
private fun TeamRow(team: TeamScore, game: Game) {
    // In a final, dim the losing side so the winner stands out.
    val dimmed = game.state == GameState.FINAL && !team.isWinner
    val emphasis = if (dimmed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AsyncImage(
            model = team.logoUrl,
            contentDescription = null,
            modifier = Modifier.size(32.dp),
        )
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                team.rank?.let {
                    Text(
                        "$it ",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    team.shortName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (dimmed) FontWeight.Normal else FontWeight.SemiBold,
                    color = emphasis,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (team.hasPossession) {
                    Icon(
                        Icons.Filled.SportsFootball,
                        contentDescription = "Has possession",
                        modifier = Modifier.padding(start = 6.dp).size(14.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            team.record?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        team.score?.let {
            Text(
                it,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = if (dimmed) FontWeight.Normal else FontWeight.Bold,
                color = emphasis,
            )
        }
    }
}
