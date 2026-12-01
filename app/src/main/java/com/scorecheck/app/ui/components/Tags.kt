package com.scorecheck.app.ui.components

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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

/**
 * Upcoming and live games with something on the line, game id → tag: "Division race", "Conf race",
 * "Playoff race" or "CFP bubble".
 */
val LocalRaceTags = staticCompositionLocalOf { emptyMap<String, String>() }

/** The small amber race tag under the matchup on upcoming and live games; outlined for the CFP bubble. */
@Composable
fun DivisionRaceTag(text: String = "Division race", modifier: Modifier = Modifier) {
    val bubble = text == "CFP bubble"
    Text(
        text,
        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 13.sp),
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.tertiary,                     // scoreboard amber, so it stands out
        maxLines = 1,
        modifier = modifier
            .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
            .then(if (bubble) Modifier.border(1.dp, MaterialTheme.colorScheme.tertiary, RoundedCornerShape(6.dp)) else Modifier)
            .padding(horizontal = 5.dp),
    )
}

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

/** Tense: pink. Shootout: light blue. Comeback: violet. Nail-biter: red (deeper than the Upset tag's red-pink). */
val ExcitePink = Color(0xFFFF6BD6)
val ExciteViolet = Color(0xFFB78CFF)
val ExciteLightBlue = Color(0xFF7FD1FF)
val ExciteRed = Color(0xFFFF3B3B)

@Composable
fun exciteColor(level: ExciteLevel): Color = when (level) {
    ExciteLevel.RESTING -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    ExciteLevel.TENSE -> ExcitePink
    ExciteLevel.RACING -> ExciteLightBlue
    ExciteLevel.COMEBACK -> ExciteViolet
    ExciteLevel.NAIL_BITER -> ExciteRed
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
 * The excitement meter in the chosen style (heart monitor by default), beating on the shared
 * heart clock: the trace sweeps left to right once per beat, bright at the leading dot and fading behind it. Resting is a flat line with a slow dot; each level beats faster and taller.
 */
@Composable
fun Heartbeat(level: ExciteLevel, modifier: Modifier = Modifier, width: Dp = 20.dp, height: Dp = 12.dp) {
    val color = exciteColor(level)
    val (beatMs, amp) = when (level) {
        // Each divides HEART_PERIOD exactly, so one shared clock drives them all.
        ExciteLevel.RESTING -> 14000 to 0f         // a flatline, the dot barely drifting across
        ExciteLevel.TENSE -> 1750 to 0.65f         // steady
        ExciteLevel.RACING, ExciteLevel.COMEBACK -> 1500 to 0.85f   // shootout / comeback: faster
        ExciteLevel.NAIL_BITER -> 875 to 1f        // fast
    }
    // Every heartbeat reads the app's one heart clock (see ProvideHeartClock), so all of a level
    // beat at the same speed and in step, wherever they are on screen. Read while drawing only.
    val clock = LocalHeartClock.current ?: rememberInfiniteTransition(label = "heart").animateFloat(
        0f, HEART_PERIOD.toFloat(), infiniteRepeatable(androidx.compose.animation.core.tween(HEART_PERIOD, easing = androidx.compose.animation.core.LinearEasing)), label = "clock",
    )
    val style = LocalExciteIcon.current
    val desc = Modifier.semantics { contentDescription = level.label.ifEmpty { "Resting" } }
    when (style) {
        com.scorecheck.app.data.ExciteIcon.HEARTBEAT -> HeartTrace(clock, beatMs, amp, color, modifier.size(width, height).then(desc))
        com.scorecheck.app.data.ExciteIcon.METER -> MeterIcon(clock, beatMs, level, color, modifier.size(width, height).then(desc))
        com.scorecheck.app.data.ExciteIcon.GAUGE -> GaugeIcon(clock, beatMs, level, color, modifier.size(height + 4.dp, height).then(desc))
        com.scorecheck.app.data.ExciteIcon.ROAR -> RoarIcon(clock, beatMs, amp, color, modifier.size(width, height).then(desc))
        com.scorecheck.app.data.ExciteIcon.FLAME -> FlameIcon(clock, beatMs, level, color, modifier.size(height, height).then(desc))
        com.scorecheck.app.data.ExciteIcon.SONAR -> SonarIcon(clock, beatMs, level, color, modifier.size(height + 2.dp, height).then(desc))
        com.scorecheck.app.data.ExciteIcon.WAVE -> WaveIcon(clock, beatMs, level, amp, color, modifier.size(width, height).then(desc))
        com.scorecheck.app.data.ExciteIcon.THERMO -> ThermoIcon(clock, beatMs, level, color, modifier.size(width, height).then(desc))
    }
}

/** The heart monitor: the trace sweeps left to right once per beat, bright at the dot, fading behind. */
@Composable
private fun HeartTrace(clock: androidx.compose.runtime.State<Float>, beatMs: Int, amp: Float, color: Color, modifier: Modifier) {
    val samples = remember { FloatArray(SAMPLES + 1) { ecg(it / SAMPLES.toFloat()) } }
    val path = remember { androidx.compose.ui.graphics.Path() }
    Canvas(modifier) {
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


/** Signal bars: more of the four light up as it heats up, with a ripple running up them each beat. */
@Composable
private fun MeterIcon(clock: androidx.compose.runtime.State<Float>, beatMs: Int, level: ExciteLevel, color: Color, modifier: Modifier) {
    val lit = when (level) { ExciteLevel.RESTING -> 1; ExciteLevel.TENSE -> 2; ExciteLevel.RACING, ExciteLevel.COMEBACK -> 3; ExciteLevel.NAIL_BITER -> 4 }
    Canvas(modifier) {
        val phase = (clock.value % beatMs) / beatMs
        val gap = size.width * 0.08f
        val bw = (size.width - gap * 3) / 4
        for (k in 0 until 4) {
            val h = size.height * (0.35f + 0.65f * (k + 1) / 4f)
            val on = k < lit && level != ExciteLevel.RESTING
            // The ripple: each lit bar brightens as the wave passes it.
            val wave = (1f - kotlin.math.abs(phase * 5f - 0.5f - k).coerceAtMost(1f))
            val a = when {
                level == ExciteLevel.RESTING -> if (k == 0) 0.5f + 0.3f * wave else 0.18f
                on -> 0.65f + 0.35f * wave
                else -> 0.18f
            }
            drawRoundRect(
                color.copy(alpha = color.alpha * a),
                topLeft = Offset(k * (bw + gap), size.height - h),
                size = androidx.compose.ui.geometry.Size(bw, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(bw / 3),
            )
        }
    }
}

/** A little speedometer: the arc fills and the needle swings right as it heats up, twitching each beat. */
@Composable
private fun GaugeIcon(clock: androidx.compose.runtime.State<Float>, beatMs: Int, level: ExciteLevel, color: Color, modifier: Modifier) {
    val target = when (level) {
        ExciteLevel.RESTING -> 0.06f
        ExciteLevel.TENSE -> 0.4f
        ExciteLevel.RACING, ExciteLevel.COMEBACK -> 0.7f
        ExciteLevel.NAIL_BITER -> 0.93f
    }
    Canvas(modifier) {
        val phase = (clock.value % beatMs) / beatMs
        val twitch = if (level == ExciteLevel.RESTING) 0f else 0.06f * kotlin.math.sin(phase * 2 * Math.PI.toFloat())
        val v = (target + twitch).coerceIn(0f, 1f)
        val stroke = 1.8.dp.toPx()
        val hub = stroke * 0.9f
        val r = minOf(size.width / 2 - stroke / 2, size.height - hub - stroke / 2)
        val c = Offset(size.width / 2, size.height - hub)
        val box = androidx.compose.ui.geometry.Rect(c.x - r, c.y - r, c.x + r, c.y + r)
        drawArc(color.copy(alpha = color.alpha * 0.3f), 180f, 180f, false, box.topLeft, box.size,
            style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = StrokeCap.Round))
        drawArc(color, 180f, 180f * v, false, box.topLeft, box.size,
            style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = StrokeCap.Round))
        val ang = Math.PI * (1 + v)
        val tip = Offset(c.x + (r * 0.85f * kotlin.math.cos(ang)).toFloat(), c.y + (r * 0.85f * kotlin.math.sin(ang)).toFloat())
        drawLine(color, c, tip, stroke * 0.85f, StrokeCap.Round)
        drawCircle(color, hub, c)
    }
}

/** Crowd roar: five sound bars bouncing, taller and faster as it heats up; still and low at rest. */
@Composable
private fun RoarIcon(clock: androidx.compose.runtime.State<Float>, beatMs: Int, amp: Float, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val phase = (clock.value % beatMs) / beatMs
        val n = 5
        val gap = size.width * 0.07f
        val bw = (size.width - gap * (n - 1)) / n
        for (k in 0 until n) {
            // Each bar on its own offset, so they bounce like a level meter.
            val wobble = 0.5f + 0.5f * kotlin.math.sin((phase + k * 0.23f) * 2 * Math.PI.toFloat())
            val shape = floatArrayOf(0.55f, 0.8f, 1f, 0.8f, 0.55f)[k]
            val h = size.height * (0.18f + 0.82f * amp * shape * (0.45f + 0.55f * wobble))
            drawRoundRect(
                color,
                topLeft = Offset(k * (bw + gap), (size.height - h) / 2),
                size = androidx.compose.ui.geometry.Size(bw, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(bw / 2),
            )
        }
    }
}

/** A flame: an ember at rest, growing taller and flickering faster as it heats up. */
@Composable
private fun FlameIcon(clock: androidx.compose.runtime.State<Float>, beatMs: Int, level: ExciteLevel, color: Color, modifier: Modifier) {
    val path = remember { androidx.compose.ui.graphics.Path() }
    val size0 = when (level) {
        ExciteLevel.RESTING -> 0f
        ExciteLevel.TENSE -> 0.65f
        ExciteLevel.RACING, ExciteLevel.COMEBACK -> 0.85f
        ExciteLevel.NAIL_BITER -> 1f
    }
    Canvas(modifier) {
        val phase = (clock.value % beatMs) / beatMs
        val w = size.width; val h = size.height
        if (level == ExciteLevel.RESTING) {
            drawCircle(color, radius = h * 0.14f, center = Offset(w / 2, h * 0.82f))
            return@Canvas
        }
        val wave = kotlin.math.sin(phase * 2 * Math.PI).toFloat()
        val fh = h * size0 * (0.9f + 0.1f * wave)
        val sway = w * 0.08f * wave
        val base = h * 0.98f
        val top = Offset(w / 2 + sway, base - fh)
        path.reset()
        path.moveTo(w / 2, base)
        path.cubicTo(w * 0.05f, base, w * 0.12f, base - fh * 0.55f, top.x, top.y)
        path.cubicTo(w * 0.88f, base - fh * 0.55f, w * 0.95f, base, w / 2, base)
        path.close()
        drawPath(path, color)
        // A brighter core.
        drawCircle(Color.White.copy(alpha = 0.35f), radius = w * 0.13f, center = Offset(w / 2, base - fh * 0.22f))
    }
}

/** Sonar: a dot sending out rings, more of them and faster as it heats up; a still dot at rest. */
@Composable
private fun SonarIcon(clock: androidx.compose.runtime.State<Float>, beatMs: Int, level: ExciteLevel, color: Color, modifier: Modifier) {
    val rings = when (level) { ExciteLevel.RESTING -> 0; ExciteLevel.TENSE -> 1; ExciteLevel.RACING, ExciteLevel.COMEBACK -> 2; ExciteLevel.NAIL_BITER -> 3 }
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val maxR = minOf(size.width, size.height) / 2
        val phase = (clock.value % beatMs) / beatMs
        for (k in 0 until rings) {
            val t = (phase + k.toFloat() / rings) % 1f
            drawCircle(
                color.copy(alpha = color.alpha * (1f - t)),
                radius = maxR * (0.25f + 0.75f * t),
                center = c,
                style = androidx.compose.ui.graphics.drawscope.Stroke(1.3.dp.toPx()),
            )
        }
        drawCircle(color, radius = maxR * 0.22f, center = c)
    }
}

/** Wave: a line that swells into a rolling wave, taller and choppier as it heats up; flat at rest. */
@Composable
private fun WaveIcon(clock: androidx.compose.runtime.State<Float>, beatMs: Int, level: ExciteLevel, amp: Float, color: Color, modifier: Modifier) {
    val path = remember { androidx.compose.ui.graphics.Path() }
    val cycles = when (level) {
        ExciteLevel.RESTING -> 1f
        ExciteLevel.TENSE -> 1.5f
        ExciteLevel.RACING, ExciteLevel.COMEBACK -> 2f
        ExciteLevel.NAIL_BITER -> 2.5f
    }
    Canvas(modifier) {
        val phase = (clock.value % beatMs) / beatMs
        val mid = size.height / 2
        val a = size.height * 0.42f * amp
        path.reset()
        val steps = 32
        for (i in 0..steps) {
            val x = size.width * i / steps
            val y = mid - a * kotlin.math.sin((i.toFloat() / steps * cycles - phase) * 2 * Math.PI).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = androidx.compose.ui.graphics.drawscope.Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

/** Thermometer: a bulb and tube filling with heat, higher as it heats up, pulsing each beat. */
@Composable
private fun ThermoIcon(clock: androidx.compose.runtime.State<Float>, beatMs: Int, level: ExciteLevel, color: Color, modifier: Modifier) {
    val fill = when (level) {
        ExciteLevel.RESTING -> 0.1f
        ExciteLevel.TENSE -> 0.45f
        ExciteLevel.RACING, ExciteLevel.COMEBACK -> 0.7f
        ExciteLevel.NAIL_BITER -> 0.95f
    }
    Canvas(modifier) {
        val phase = (clock.value % beatMs) / beatMs
        val pulse = if (level == ExciteLevel.RESTING) 0f else 0.05f * kotlin.math.sin(phase * 2 * Math.PI).toFloat()
        val h = size.height
        val bulbR = h * 0.36f
        val tube = h * 0.3f
        val bulbC = Offset(bulbR, h / 2)
        val tubeStart = bulbC.x
        val tubeLen = size.width - tubeStart - tube / 2
        // The glass.
        drawRoundRect(
            color.copy(alpha = color.alpha * 0.3f),
            topLeft = Offset(tubeStart, h / 2 - tube / 2),
            size = androidx.compose.ui.geometry.Size(tubeLen + tube / 2, tube),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(tube / 2),
        )
        // The heat.
        drawRoundRect(
            color,
            topLeft = Offset(tubeStart, h / 2 - tube / 2),
            size = androidx.compose.ui.geometry.Size((tubeLen + tube / 2) * (fill + pulse).coerceIn(0.05f, 1f), tube),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(tube / 2),
        )
        drawCircle(color, radius = bulbR, center = bulbC)
    }
}

/** Which excitement icon to draw (Settings → Theme). */
val LocalExciteIcon = staticCompositionLocalOf { com.scorecheck.app.data.ExciteIcon.DEFAULT }

private const val SAMPLES = 40

/** The heart clock's loop, in ms: every level's beat length divides it. */
private const val HEART_PERIOD = 210_000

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
 * The excitement tag: a coloured pill with the heartbeat and its level ("Shootout"); just a faded
 * flatline, no words, while the game is resting. [iconOnly] drops the word (unused on cards now).
 */
@Composable
fun ExciteTag(level: ExciteLevel, modifier: Modifier = Modifier, iconOnly: Boolean = false) {
    if (level == ExciteLevel.RESTING) {
        // Nothing to see below Tense: an empty space the size of a tag, so cards keep one height.
        Spacer(modifier.size(width = 20.dp, height = 15.dp))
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
