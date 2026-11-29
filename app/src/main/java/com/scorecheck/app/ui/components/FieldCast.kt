package com.scorecheck.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import com.scorecheck.app.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scorecheck.app.data.FieldState
import com.scorecheck.app.data.Game

private val FieldGreen = Color(0xFF3E9B4F)
private val FieldGreenDark = Color(0xFF358744)
private val FieldEdge = Color(0xFF2B6E38)
private val FirstDownYellow = Color(0xFFFFD60A)
private val ScrimmageBlue = Color(0xFF4C8DFF)
private val BallBrown = Color(0xFF8B4A1F)
private val RedZone = Color(0xFFFF5A4E)

/** Away/home colours for the field: the teams' own, kept distinct; plain greys without data. */
private fun fieldColors(game: Game): Pair<Color, Color> =
    TeamColors.matchup(game.away, game.home) ?: (Color(0xFF5A6B8C) to Color(0xFF8C5A5A))

/**
 * The game pop-up's gamecast: a field in slight perspective with each end zone in its team's
 * colour, the line of scrimmage, the first-down line, the drive so far and the ball.
 */
@Composable
fun FootballFieldCast(game: Game, field: FieldState, modifier: Modifier = Modifier) {
    val (awayColor, homeColor) = remember(game.away, game.home) { fieldColors(game) }
    val homeHasBall = field.possessionId == game.home.id
    val offense = when (field.possessionId) {
        game.home.id -> game.home
        game.away.id -> game.away
        else -> null
    }
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
    val endZoneStyle = TextStyle(color = Color.White.copy(alpha = 0.9f), fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)

    Column(modifier) {
        // Current drive: who has it, down and distance, where it started.
        if (offense != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TeamLogo(offense.logoUrl, 18.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    listOfNotNull(field.downText, field.possessionText).joinToString("  ·  "),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (field.isRedZone) RedZone else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                field.driveSummary?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        Canvas(Modifier.fillMaxWidth().height(66.dp)) {
            val fieldH = size.height - 14.dp.toPx()
            val inset = size.width * 0.05f
            // x for a point [f] (0..1 across, end line to end line) at height [y] of the field.
            fun xAt(f: Float, y: Float): Float {
                val left = inset * (1f - y / fieldH)
                return left + f * (size.width - 2 * left)
            }
            fun yards(fromLeft: Float) = (10f + fromLeft) / 120f        // 10-yard end zones
            fun band(f0: Float, f1: Float, color: Color) {
                val p = Path().apply {
                    moveTo(xAt(f0, 0f), 0f); lineTo(xAt(f1, 0f), 0f)
                    lineTo(xAt(f1, fieldH), fieldH); lineTo(xAt(f0, fieldH), fieldH); close()
                }
                drawPath(p, color)
            }
            fun line(f: Float, color: Color, width: Float) =
                drawLine(color, Offset(xAt(f, 0f), 0f), Offset(xAt(f, fieldH), fieldH), width)

            // Turf in 10-yard stripes, then the end zones.
            for (i in 0 until 10) band(yards(i * 10f), yards(i * 10f + 10f), if (i % 2 == 0) FieldGreen else FieldGreenDark)
            band(0f, yards(0f), awayColor)
            band(yards(100f), 1f, homeColor)
            for (i in 1..9) line(yards(i * 10f), Color.White.copy(alpha = 0.35f), 1.dp.toPx())
            line(yards(0f), Color.White.copy(alpha = 0.8f), 2.dp.toPx())
            line(yards(100f), Color.White.copy(alpha = 0.8f), 2.dp.toPx())
            // Sideline lip.
            drawRect(FieldEdge, Offset(0f, fieldH), Size(size.width, 3.dp.toPx()))

            // Team names in the end zones.
            endZoneText(measurer, game.away.abbreviation, (xAt(0f, fieldH / 2) + xAt(yards(0f), fieldH / 2)) / 2, fieldH / 2, endZoneStyle, -90f)
            endZoneText(measurer, game.home.abbreviation, (xAt(yards(100f), fieldH / 2) + xAt(1f, fieldH / 2)) / 2, fieldH / 2, endZoneStyle, 90f)

            val ball = yards(field.ballFromLeft.toFloat())
            field.firstDownFromLeft(homeHasBall)?.let { line(yards(it.toFloat()), FirstDownYellow, 3.dp.toPx()) }
            if (offense != null) line(ball, ScrimmageBlue, 3.dp.toPx())

            // The drive so far: a dashed arc from where it started to the ball.
            val ballY = fieldH * 0.55f
            field.driveStartFromLeft?.takeIf { offense != null && it != field.ballFromLeft }?.let { start ->
                val sx = xAt(yards(start.toFloat()), ballY)
                val bx = xAt(ball, ballY)
                val arc = Path().apply {
                    moveTo(sx, ballY)
                    quadraticTo((sx + bx) / 2, ballY - fieldH * 0.75f, bx, ballY)
                }
                drawPath(arc, Color.White.copy(alpha = 0.85f), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))))
                drawCircle(Color.White, 5.dp.toPx(), Offset(sx, ballY))
                drawCircle(ScrimmageBlue, 3.5f.dp.toPx(), Offset(sx, ballY))
            }
            drawBall(Offset(xAt(ball, ballY), ballY), scale = 0.8f)

            // Yard numbers under the field.
            val labels = listOf(10 to "10", 20 to "20", 30 to "30", 40 to "40", 50 to "50", 60 to "40", 70 to "30", 80 to "20", 90 to "10")
            labels.forEach { (y, t) ->
                val m = measurer.measure(t, labelStyle)
                drawText(m, topLeft = Offset(xAt(yards(y.toFloat()), fieldH) - m.size.width / 2, size.height - m.size.height))
            }
        }
        field.lastPlay?.let {
            Spacer(Modifier.height(6.dp))
            Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold))
                    append("Last play  ")
                    pop()
                    append(it)
                },
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The standard score card's mini gamecast: a thin track with the end zones in team colours,
 * the drive so far in the offense's colour, the ball and the first-down marker, and the ball's
 * spot written above it.
 */
@Composable
fun MiniFieldCast(game: Game, field: FieldState, modifier: Modifier = Modifier) {
    val (awayColor, homeColor) = remember(game.away, game.home) { fieldColors(game) }
    val homeHasBall = field.possessionId == game.home.id
    val offenseColor = when (field.possessionId) {
        game.home.id -> homeColor
        game.away.id -> awayColor
        else -> null
    }
    val measurer = rememberTextMeasurer()
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val tick = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
    val labelColor = if (field.isRedZone) RedZone else offenseColor ?: MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = TextStyle(color = labelColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)

    // The spot label is text, so leave it room to grow with the text size setting.
    val labelRoom = 14.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
    Canvas(modifier.fillMaxWidth().height(labelRoom + 8.dp)) {
        val trackY = labelRoom.toPx()
        val trackH = 4.dp.toPx()
        val zone = size.width / 12f                                   // each end zone = 10 of 120 yards
        fun x(fromLeft: Int) = zone + fromLeft / 100f * (size.width - 2 * zone)

        drawRoundRect(track, Offset(0f, trackY), Size(size.width, trackH), CornerRadius(trackH / 2))
        drawRoundRect(awayColor.copy(alpha = 0.8f), Offset(0f, trackY), Size(zone, trackH), CornerRadius(trackH / 2))
        drawRoundRect(homeColor.copy(alpha = 0.8f), Offset(size.width - zone, trackY), Size(zone, trackH), CornerRadius(trackH / 2))
        for (i in 1..9) {
            val tx = x(i * 10)
            drawLine(tick, Offset(tx, trackY + trackH + 1.dp.toPx()), Offset(tx, trackY + trackH + (if (i == 5) 4f else 2.5f).dp.toPx()), 1.dp.toPx())
        }

        val ballX = x(field.ballFromLeft)
        // The drive so far, fading in from where it started.
        val start = field.driveStartFromLeft
        if (offenseColor != null && start != null && start != field.ballFromLeft) {
            val sx = x(start)
            drawRect(
                Brush.horizontalGradient(listOf(offenseColor.copy(alpha = 0f), offenseColor), startX = sx, endX = ballX),
                Offset(minOf(sx, ballX), trackY),
                Size(kotlin.math.abs(ballX - sx), trackH),
            )
        }
        field.firstDownFromLeft(homeHasBall)?.let {
            val fx = x(it)
            drawLine(FirstDownYellow, Offset(fx, trackY - 3.dp.toPx()), Offset(fx, trackY + trackH + 3.dp.toPx()), 2.dp.toPx())
        }
        drawBall(Offset(ballX, trackY + trackH / 2), scale = 0.62f)

        field.possessionText?.let { t ->
            val m = measurer.measure(t, labelStyle)
            val lx = (ballX - m.size.width / 2).coerceIn(0f, size.width - m.size.width)
            drawText(m, topLeft = Offset(lx, 0f))
        }
    }
}

private fun DrawScope.drawBall(center: Offset, scale: Float = 1f) {
    val w = 18.dp.toPx() * scale
    val h = 11.dp.toPx() * scale
    drawOval(Color.White, Offset(center.x - w / 2 - 1.5f, center.y - h / 2 - 1.5f), Size(w + 3f, h + 3f))
    drawOval(BallBrown, Offset(center.x - w / 2, center.y - h / 2), Size(w, h))
    // Laces.
    drawLine(Color.White, Offset(center.x - w * 0.22f, center.y), Offset(center.x + w * 0.22f, center.y), 1.2f.dp.toPx() * scale)
    for (i in -1..1) {
        val lx = center.x + i * w * 0.11f
        drawLine(Color.White, Offset(lx, center.y - h * 0.18f), Offset(lx, center.y + h * 0.18f), 1.dp.toPx() * scale)
    }
}

private fun DrawScope.endZoneText(
    measurer: androidx.compose.ui.text.TextMeasurer,
    text: String,
    cx: Float,
    cy: Float,
    style: TextStyle,
    degrees: Float,
) {
    if (text.isBlank()) return
    val m = measurer.measure(text, style)
    // Turned sideways, reading toward the field, like a painted end zone.
    rotate(degrees, Offset(cx, cy)) {
        drawText(m, topLeft = Offset(cx - m.size.width / 2, cy - m.size.height / 2))
    }
}

