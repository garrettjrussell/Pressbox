package com.scorecheck.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.scorecheck.app.ui.components.TeamColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Stat bars and logo glows: each team in its own colour, visible on a dark card, never alike. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TeamColorsTest {
    private fun pick(a: String, aAlt: String?, h: String, hAlt: String?) =
        TeamColors.matchup(TeamColors.candidates(a, aAlt), TeamColors.candidates(h, hAlt))!!

    @Test fun differentColoursKeepTheirPrimaries() {
        val (osu, mich) = pick("ba0c2f", "a8adb4", "00274c", "ffcb05")
        assertEquals(TeamColors.parse("ba0c2f"), osu)
        assertEquals(TeamColors.parse("ffcb05"), mich)          // navy is too dark: Michigan's maize instead
    }

    @Test fun darkPrimaryWithPlainAlternateIsLightened() {
        // Kentucky blue with a white alternate: a lighter blue, not white.
        val (uk, lou) = pick("0033a0", "ffffff", "c9001f", "ffffff")
        assertTrue(uk.luminance() >= 0.07f)
        assertTrue(uk.blue > uk.red && uk.blue > uk.green)
        assertEquals(TeamColors.parse("c9001f"), lou)
    }

    @Test fun sameColoursAreSeparated() {
        // Two red-and-white teams: home falls back to its white.
        val (a, h) = pick("cc0000", "ffffff", "c9001f", "ffffff")
        assertEquals(TeamColors.parse("cc0000"), a)
        assertEquals(Color.White, h)
        // Identical one-colour teams: home gets a different hue.
        val (x, y) = pick("cc0000", null, "cc0000", null)
        assertTrue(TeamColors.distance(x, y) >= 0.28f)
    }

    @Test fun noColoursNoMatchup() {
        assertNull(TeamColors.matchup(emptyList(), TeamColors.candidates("cc0000", null)))
    }
}
