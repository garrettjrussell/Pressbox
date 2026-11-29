package com.scorecheck.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsBaseball
import androidx.compose.material.icons.filled.SportsFootball
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.scorecheck.app.ui.components.Text

/** What kind of score a play was, for its icon. */
internal enum class ScoreKind { TOUCHDOWN, FIELD_GOAL, EXTRA_POINT, TWO_POINT, SAFETY, GOAL, RUN, OTHER }

/** From ESPN's play type ("Passing Touchdown", "Field Goal Good", "Goal") and the sport. */
internal fun scoreKind(type: String?, text: String, rules: Periods): ScoreKind {
    if (rules.name == "Inning") return ScoreKind.RUN
    if (rules.soccer) return ScoreKind.GOAL
    val t = (type ?: "").lowercase()
    val all = "$t ${text.lowercase()}"
    return when {
        "field goal" in t -> ScoreKind.FIELD_GOAL
        "safety" in t -> ScoreKind.SAFETY
        "two-point" in t || "two point" in t || "2pt" in t -> ScoreKind.TWO_POINT
        "extra point" in t || t == "pat" -> ScoreKind.EXTRA_POINT
        "touchdown" in t || "touchdown" in all -> ScoreKind.TOUCHDOWN
        "field goal" in all -> ScoreKind.FIELD_GOAL
        else -> ScoreKind.OTHER
    }
}

/**
 * A small icon for a scoring play: a football for a touchdown, goalposts for a field goal or
 * extra point, a football with a 2 for a two-point conversion, a 2 tag for a safety, a soccer
 * ball for a goal and a baseball for a run.
 */
@Composable
internal fun ScoringIcon(kind: ScoreKind, size: Dp = 16.dp, color: Color = com.scorecheck.app.ui.theme.LocalGameColors.current.liveText) {
    when (kind) {
        ScoreKind.TOUCHDOWN -> Icon(Icons.Filled.SportsFootball, contentDescription = "Touchdown", tint = color, modifier = Modifier.size(size))
        ScoreKind.FIELD_GOAL -> Goalposts(size, color, "Field goal")
        ScoreKind.EXTRA_POINT -> Goalposts(size, color, "Extra point")
        ScoreKind.TWO_POINT -> Box(Modifier.size(size)) {
            Icon(Icons.Filled.SportsFootball, contentDescription = "Two-point conversion", tint = color, modifier = Modifier.size(size * 0.8f))
            NumberTag("2", color, Modifier.align(Alignment.BottomEnd).offset(x = 2.dp, y = 2.dp))
        }
        ScoreKind.SAFETY -> Box(Modifier.size(size), contentAlignment = Alignment.Center) { NumberTag("2", color, Modifier, big = true) }
        ScoreKind.GOAL -> Icon(Icons.Filled.SportsSoccer, contentDescription = "Goal", tint = color, modifier = Modifier.size(size))
        ScoreKind.RUN -> Icon(Icons.Filled.SportsBaseball, contentDescription = "Run", tint = color, modifier = Modifier.size(size))
        ScoreKind.OTHER -> {}
    }
}

/** Football goalposts: two uprights on a crossbar, on a single post. Drawn, since Material has none. */
@Composable
private fun Goalposts(size: Dp, color: Color, description: String) {
    Canvas(
        Modifier
            .size(size)
            .then(Modifier.semanticsDescription(description)),
    ) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.13f
        val bar = h * 0.58f
        val left = w * 0.18f
        val right = w * 0.82f
        drawLine(color, Offset(left, h * 0.08f), Offset(left, bar), stroke, StrokeCap.Round)
        drawLine(color, Offset(right, h * 0.08f), Offset(right, bar), stroke, StrokeCap.Round)
        drawLine(color, Offset(left, bar), Offset(right, bar), stroke, StrokeCap.Round)
        drawLine(color, Offset(w / 2, bar), Offset(w / 2, h * 0.95f), stroke, StrokeCap.Round)
    }
}

/** A tiny filled tag with a number, like the 2 of a two-point play or a safety. */
@Composable
private fun NumberTag(text: String, color: Color, modifier: Modifier, big: Boolean = false) {
    Box(
        modifier
            .size(if (big) 14.dp else 9.dp)
            .background(color, RoundedCornerShape(if (big) 3.dp else 2.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = MaterialTheme.colorScheme.surface,
            fontSize = if (big) 10.sp else 7.sp,
            lineHeight = if (big) 10.sp else 7.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

private fun Modifier.semanticsDescription(text: String): Modifier =
    this.semantics { contentDescription = text }

