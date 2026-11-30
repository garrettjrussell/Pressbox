package com.scorecheck.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scorecheck.app.data.UpsetLevel
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.graphics.graphicsLayer

/** Ids of the games on screen that are hot right now; empty when hot tags are switched off. */
val LocalHotIds = staticCompositionLocalOf { emptySet<String>() }

/** "Divisional" / "Conference" for the games on screen, by game id. */
val LocalMatchupLabels = staticCompositionLocalOf { emptyMap<String, String>() }

/** The small matchup label under a card's status ("Divisional", "Conference"). */
@Composable
fun MatchupLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
        maxLines = 1,
        modifier = modifier,
    )
}

/** Games with an upset on: game id → how it's going (sets the tag's colour). */
val LocalUpsetLevels = staticCompositionLocalOf { emptyMap<String, UpsetLevel>() }

/** Upset red-pink: distinct from the Hot orange, the winner amber and the live green. */
val UpsetRed = Color(0xFFFF5C7A)
/** Close call: the favorite tied or barely ahead. Yellower than the Hot flame. */
val UpsetOrange = Color(0xFFFFA62B)
/** Before kickoff: the sportsbook likes the lower-ranked team. */
val UpsetGreen = Color(0xFF6FDC8C)

fun upsetColor(level: UpsetLevel?): Color = when (level) {
    UpsetLevel.PREGAME -> UpsetGreen
    UpsetLevel.CLOSE -> UpsetOrange
    else -> UpsetRed
}

/** A small "Upset" pill with a bolt (or just the bolt on grid tiles), coloured by [level]. */
@Composable
fun UpsetTag(modifier: Modifier = Modifier, compact: Boolean = false, level: UpsetLevel? = UpsetLevel.ON, tight: Boolean = false) {
    val color = upsetColor(level)
    if (compact) {
        Icon(Icons.Filled.Bolt, contentDescription = "Upset", tint = color, modifier = modifier.size(11.dp).zap())
        return
    }
    Row(
        modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
            .padding(horizontal = if (tight) 3.dp else 5.dp, vertical = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Bolt, contentDescription = null, tint = color, modifier = Modifier.size(if (tight) 11.dp else 12.dp).zap())
        Spacer(Modifier.width(if (tight) 1.dp else 2.dp))
        Text("Upset", style = MaterialTheme.typography.labelSmall.copy(lineHeight = 13.sp), fontWeight = FontWeight.Bold, color = color, maxLines = 1)
    }
}

/** Flame orange: warmer than the winner amber so the two never get confused. */
val HotOrange = Color(0xFFFF7A45)

/** A small "Hot" pill with a flame, shown on hot live games. */
@Composable
fun HotTag(modifier: Modifier = Modifier, compact: Boolean = false, tight: Boolean = false) {
    if (compact) {
        Icon(Icons.Filled.LocalFireDepartment, contentDescription = "Hot game", tint = HotOrange, modifier = modifier.size(11.dp).flicker())
        return
    }
    Row(
        modifier
            .background(HotOrange.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
            .padding(horizontal = if (tight) 3.dp else 5.dp, vertical = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = HotOrange, modifier = Modifier.size(if (tight) 11.dp else 12.dp).flicker())
        Spacer(Modifier.width(if (tight) 1.dp else 2.dp))
        Text("Hot", style = MaterialTheme.typography.labelSmall.copy(lineHeight = 13.sp), fontWeight = FontWeight.Bold, color = HotOrange, maxLines = 1)
    }
}

/** A gentle flicker for the flame: it swells and dims a little, unevenly, like a real one. */
@Composable
private fun Modifier.flicker(): Modifier {
    val t = rememberInfiniteTransition(label = "flame")
    val f by t.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(keyframes {
            durationMillis = 1400
            0f at 0; 1f at 260; 0.35f at 520; 0.85f at 820; 0.2f at 1100; 0f at 1400
        }),
        label = "flicker",
    )
    return graphicsLayer {
        scaleX = 0.92f + 0.12f * f
        scaleY = 0.9f + 0.18f * f
        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)   // grows from its base
        alpha = 0.8f + 0.2f * f
    }
}

/** A quick double flash for the bolt every couple of seconds. */
@Composable
private fun Modifier.zap(): Modifier {
    val t = rememberInfiniteTransition(label = "bolt")
    val a by t.animateFloat(
        initialValue = 1f, targetValue = 1f,
        animationSpec = infiniteRepeatable(keyframes {
            durationMillis = 2200
            1f at 0; 1f at 1500; 0.25f at 1580; 1f at 1660; 0.25f at 1740; 1f at 1840
        }),
        label = "zap",
    )
    return graphicsLayer { alpha = a; scaleX = 0.9f + 0.1f * a; scaleY = 0.9f + 0.1f * a }
}
