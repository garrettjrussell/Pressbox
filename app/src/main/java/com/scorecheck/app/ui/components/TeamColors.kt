package com.scorecheck.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.scorecheck.app.data.TeamScore
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Team colours for the game pop-up (logo glows and stat bars), picked from ESPN's primary and
 * alternate colours so each team is visible on a dark card and the two teams never look alike.
 */
object TeamColors {
    /** Below this, a colour disappears into the dark card. */
    private const val MIN_LUMINANCE = 0.07f
    /** RGB distance under which two teams' colours read as the same. */
    private const val MIN_DISTANCE = 0.28f

    fun parse(hex: String?): Color? {
        val h = hex?.removePrefix("#")?.takeIf { it.length == 6 } ?: return null
        return h.toLongOrNull(16)?.let { Color(0xFF000000 or it) }
    }

    /** One team's choices, best first: its primary (or a colourful alternate when that's too dark), then the other. */
    internal fun candidates(primaryHex: String?, alternateHex: String?): List<Color> {
        val primary = parse(primaryHex)
        val alternate = parse(alternateHex)
        val list = mutableListOf<Color>()
        if (primary != null) {
            if (primary.luminance() >= MIN_LUMINANCE) list += primary
            else if (alternate != null && alternate.luminance() >= MIN_LUMINANCE && alternate.saturation() > 0.35f) list += alternate
            list += visible(primary)
        }
        if (alternate != null) list += visible(alternate)
        return list.distinct()
    }

    /** Away and home colours, distinct from each other; null when ESPN gave none. */
    fun matchup(away: TeamScore, home: TeamScore): Pair<Color, Color>? =
        matchup(candidates(away.color, away.alternateColor), candidates(home.color, home.alternateColor))

    internal fun matchup(away: List<Color>, home: List<Color>): Pair<Color, Color>? {
        if (away.isEmpty() || home.isEmpty()) return null
        for (a in away) for (h in home) if (distance(a, h) >= MIN_DISTANCE) return a to h
        // Every choice clashes (both teams red and white, say): give home the opposite hue.
        val a = away.first()
        return a to visible(rotateHue(home.first(), 180f))
    }

    internal fun distance(a: Color, b: Color): Float {
        val dr = a.red - b.red; val dg = a.green - b.green; val db = a.blue - b.blue
        return sqrt(dr * dr + dg * dg + db * db)
    }

    /** Lighten a too-dark colour (navy, maroon) until it shows on the dark card. */
    private fun visible(c: Color): Color {
        var out = c
        var t = 0f
        while (out.luminance() < MIN_LUMINANCE && t < 1f) {
            t += 0.08f
            out = lerp(c, Color.White, t)
        }
        return out
    }

    private fun Color.saturation(): Float {
        val mx = max(red, max(green, blue)); val mn = min(red, min(green, blue))
        return if (mx == 0f) 0f else (mx - mn) / mx
    }

    private fun rotateHue(c: Color, degrees: Float): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt(), hsv)
        hsv[0] = (hsv[0] + degrees) % 360f
        if (hsv[1] < 0.3f) { hsv[1] = 0.6f; hsv[2] = max(hsv[2], 0.8f) }   // greys and whites: make a real colour
        return Color(android.graphics.Color.HSVToColor(hsv))
    }
}
