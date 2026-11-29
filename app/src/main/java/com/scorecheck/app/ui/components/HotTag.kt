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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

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

/** Ids of games where the favorite is losing (live) or lost (finished). */
val LocalUpsetIds = staticCompositionLocalOf { emptySet<String>() }

/** Upset red-pink: distinct from the Hot orange, the winner amber and the live green. */
val UpsetRed = Color(0xFFFF5C7A)

/** A small "Upset" pill with a bolt (or just the bolt on grid tiles); [finished] is kept for callers. */
@Composable
fun UpsetTag(modifier: Modifier = Modifier, compact: Boolean = false, finished: Boolean = false, tight: Boolean = false) {
    if (compact) {
        Icon(Icons.Filled.Bolt, contentDescription = "Upset", tint = UpsetRed, modifier = modifier.size(11.dp))
        return
    }
    Row(
        modifier
            .background(UpsetRed.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
            .padding(horizontal = if (tight) 3.dp else 5.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Bolt, contentDescription = null, tint = UpsetRed, modifier = Modifier.size(if (tight) 11.dp else 12.dp))
        Spacer(Modifier.width(if (tight) 1.dp else 2.dp))
        Text("Upset", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = UpsetRed, maxLines = 1)
    }
}

/** Flame orange: warmer than the winner amber so the two never get confused. */
val HotOrange = Color(0xFFFF7A45)

/** A small "Hot" pill with a flame, shown on hot live games. */
@Composable
fun HotTag(modifier: Modifier = Modifier, compact: Boolean = false, tight: Boolean = false) {
    if (compact) {
        Icon(Icons.Filled.LocalFireDepartment, contentDescription = "Hot game", tint = HotOrange, modifier = modifier.size(11.dp))
        return
    }
    Row(
        modifier
            .background(HotOrange.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
            .padding(horizontal = if (tight) 3.dp else 5.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = HotOrange, modifier = Modifier.size(if (tight) 11.dp else 12.dp))
        Spacer(Modifier.width(if (tight) 1.dp else 2.dp))
        Text("Hot", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = HotOrange, maxLines = 1)
    }
}

/**
 * The bottom line of a busy status column: Hot and Upset as coloured icons in the same line as the
 * matchup ("🔥⚡ Divisional"), or with their words when there's no matchup ("🔥 Hot  ⚡ Upset").
 * Keeps hot cards the same height as the others.
 */
@Composable
fun TagsLine(hot: Boolean, upset: Boolean, matchup: String?, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val words = matchup == null
        if (hot) {
            Icon(Icons.Filled.LocalFireDepartment, contentDescription = "Hot game", tint = HotOrange, modifier = Modifier.size(11.dp))
            if (words) Text("Hot", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = HotOrange, maxLines = 1)
            Spacer(Modifier.width(if (words) 5.dp else 1.dp))
        }
        if (upset) {
            Icon(Icons.Filled.Bolt, contentDescription = "Upset", tint = UpsetRed, modifier = Modifier.size(11.dp))
            if (words) Text("Upset", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = UpsetRed, maxLines = 1)
            Spacer(Modifier.width(3.dp))
        }
        if (matchup != null) MatchupLabel(matchup)
    }
}
