package com.scorecheck.app.ui.components

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scorecheck.app.data.ExciteLevel
import com.scorecheck.app.data.UpsetLevel

/** "Divisional" / "Conference" for the games on screen, by game id. */
val LocalMatchupLabels = staticCompositionLocalOf { emptyMap<String, String>() }

/** The small matchup label ("Divisional", "Conference", "SEC Champ"). */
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

// ---------------------------------------------------------------- Excitement heartbeat

/** The heartbeat of each live game on screen, by game id; empty when the heartbeat is off. */
val LocalExcitement = staticCompositionLocalOf { emptyMap<String, ExciteLevel>() }

val ExciteCyan = Color(0xFF7FD1FF)
val ExciteViolet = Color(0xFFB78CFF)
val ExcitePink = Color(0xFFFF6BD6)

@Composable
fun exciteColor(level: ExciteLevel): Color = when (level) {
    ExciteLevel.RESTING -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    ExciteLevel.TENSE -> ExciteCyan
    ExciteLevel.RACING -> ExciteViolet
    ExciteLevel.NAIL_BITER -> ExcitePink
}

/** One heartbeat across the icon: flat, a small P wave, the QRS spike, a T wave, flat again. */
private fun ecg(u: Float): Float = when {
    u < 0.18f -> 0f
    u < 0.28f -> 0.14f * kotlin.math.sin((u - 0.18f) / 0.10f * Math.PI.toFloat())
    u < 0.40f -> 0f
    u < 0.44f -> -0.18f * (u - 0.40f) / 0.04f
    u < 0.49f -> -0.18f + 1.18f * (u - 0.44f) / 0.05f
    u < 0.55f -> 1f - 1.38f * (u - 0.49f) / 0.06f
    u < 0.60f -> -0.38f + 0.38f * (u - 0.55f) / 0.05f
    u < 0.70f -> 0f
    u < 0.84f -> 0.26f * kotlin.math.sin((u - 0.70f) / 0.14f * Math.PI.toFloat())
    else -> 0f
}

/**
 * A tiny heart monitor: the trace sweeps left to right once per beat, bright at the leading dot
 * and fading behind it. Resting is a flat line with a slow dot; each level beats faster and taller.
 */
@Composable
fun Heartbeat(level: ExciteLevel, modifier: Modifier = Modifier, width: Dp = 20.dp, height: Dp = 12.dp) {
    val color = exciteColor(level)
    val (beatMs, amp) = when (level) {
        // Each divides HEART_PERIOD exactly, so one shared clock drives them all.
        ExciteLevel.RESTING -> 14000 to 0f         // a flatline, the dot barely drifting across
        ExciteLevel.TENSE -> 1750 to 0.65f         // slow
        ExciteLevel.RACING -> 875 to 0.85f         // medium-fast
        ExciteLevel.NAIL_BITER -> 350 to 1f        // really fast
    }
    // Every heartbeat reads the app's one heart clock (see ProvideHeartClock), so all of a level
    // beat at the same speed and in step, wherever they are on screen. Read while drawing only.
    val clock = LocalHeartClock.current ?: rememberInfiniteTransition(label = "heart").animateFloat(
        0f, HEART_PERIOD.toFloat(), infiniteRepeatable(androidx.compose.animation.core.tween(HEART_PERIOD, easing = androidx.compose.animation.core.LinearEasing)), label = "clock",
    )
    val samples = remember { FloatArray(SAMPLES + 1) { ecg(it / SAMPLES.toFloat()) } }
    val path = remember { androidx.compose.ui.graphics.Path() }
    Canvas(modifier.size(width, height).semantics { contentDescription = level.label.ifEmpty { "Resting" } }) {
        val stroke = 1.5.dp.toPx()
        val w = size.width
        val mid = size.height * 0.62f
        val up = size.height * 0.55f * amp
        path.reset()
        for (i in 0..SAMPLES) {
            val x = w * i / SAMPLES
            val y = mid - samples[i] * up
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val sweep = (clock.value % beatMs) / beatMs
        val headX = sweep * w
        val style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        val clear = color.copy(alpha = 0f)
        // The trace just drawn, fading out behind the leading dot...
        clipRect(right = headX) {
            drawPath(path, androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(clear, color), startX = headX - w * 0.8f, endX = headX), style = style)
        }
        // ...and what's left of the last sweep, ahead of it, nearly gone.
        clipRect(left = headX + w * 0.12f) {
            drawPath(path, androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(clear, color), startX = headX + w * 0.2f, endX = headX + w), style = style)
        }
        val i = (sweep * SAMPLES).toInt().coerceIn(0, SAMPLES)
        drawCircle(color, radius = stroke * 1.1f, center = Offset(headX, mid - samples[i] * up))
    }
}

private const val SAMPLES = 40

/** The heart clock's loop, in ms: every level's beat length divides it. */
private const val HEART_PERIOD = 14000

/** The shared heart clock: milliseconds into [HEART_PERIOD]. */
val LocalHeartClock = staticCompositionLocalOf<androidx.compose.runtime.State<Float>?> { null }

/** One clock for every heartbeat in [content]. */
@Composable
fun ProvideHeartClock(content: @Composable () -> Unit) {
    val clock = rememberInfiniteTransition(label = "heart").animateFloat(
        0f, HEART_PERIOD.toFloat(),
        infiniteRepeatable(androidx.compose.animation.core.tween(HEART_PERIOD, easing = androidx.compose.animation.core.LinearEasing)),
        label = "clock",
    )
    androidx.compose.runtime.CompositionLocalProvider(LocalHeartClock provides clock, content = content)
}

/**
 * The excitement tag: a coloured pill with the heartbeat and its level ("Racing"); just a faded
 * flatline, no words, while the game is resting. [iconOnly] drops the word (unused on cards now).
 */
@Composable
fun ExciteTag(level: ExciteLevel, modifier: Modifier = Modifier, iconOnly: Boolean = false) {
    if (level == ExciteLevel.RESTING) {
        Heartbeat(level, modifier.padding(horizontal = 4.dp, vertical = 1.dp))
        return
    }
    val color = exciteColor(level)
    Row(
        modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
            .padding(horizontal = if (iconOnly) 4.dp else 5.dp, vertical = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Heartbeat(level, Modifier.padding(vertical = 1.dp))
        if (!iconOnly) {
            Spacer(Modifier.width(3.dp))
            Text(level.label, style = MaterialTheme.typography.labelSmall.copy(lineHeight = 13.sp), fontWeight = FontWeight.Bold, color = color, maxLines = 1)
        }
    }
}

// ---------------------------------------------------------------- Upsets

/** Games with an upset on: game id → how it's going (sets the tag's colour). */
val LocalUpsetLevels = staticCompositionLocalOf { emptyMap<String, UpsetLevel>() }

/** Upset red-pink: distinct from the winner amber and the live green. */
val UpsetRed = Color(0xFFFF5C7A)
/** Close call: the favorite tied or barely ahead. */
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

/** A quick double flash for the bolt every couple of seconds. */
@Composable
private fun Modifier.zap(): Modifier {
    val a by rememberInfiniteTransition(label = "bolt").animateFloat(
        initialValue = 1f, targetValue = 1f,
        animationSpec = infiniteRepeatable(keyframes {
            durationMillis = 2200
            1f at 0; 1f at 1500; 0.25f at 1580; 1f at 1660; 0.25f at 1740; 1f at 1840
        }),
        label = "zap",
    )
    return graphicsLayer { alpha = a; scaleX = 0.9f + 0.1f * a; scaleY = 0.9f + 0.1f * a }
}
