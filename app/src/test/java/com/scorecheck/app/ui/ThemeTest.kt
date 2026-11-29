package com.scorecheck.app.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import com.scorecheck.app.data.ThemeMode
import com.scorecheck.app.ui.theme.GameColors
import com.scorecheck.app.ui.theme.LiveGreen
import com.scorecheck.app.ui.theme.LocalGameColors
import com.scorecheck.app.ui.theme.ScorecastTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Two themes: Press Box in graphite, and the same theme on true black. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThemeTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var pressBox: ColorScheme
    private lateinit var black: ColorScheme
    private lateinit var pressBoxGame: GameColors
    private lateinit var blackGame: GameColors

    private fun render() {
        compose.setContent {
            ScorecastTheme(ThemeMode.PRESS_BOX) { pressBox = MaterialTheme.colorScheme; pressBoxGame = LocalGameColors.current }
            ScorecastTheme(ThemeMode.BLACK) { black = MaterialTheme.colorScheme; blackGame = LocalGameColors.current }
        }
        compose.waitForIdle()
    }

    @Test fun pressBoxIsGraphite() {
        render()
        assertEquals(Color(0xFF141415), pressBox.background)
        assertEquals(Color(0xFFEDEDED), pressBox.onSurface)
    }

    @Test fun oledBlackIsPressBoxOnTrueBlack() {
        render()
        assertEquals(Color.Black, black.background)
        assertEquals(Color.Black, black.surface)
        // Everything but the surfaces matches Press Box.
        assertEquals(pressBox.primary, black.primary)
        assertEquals(pressBox.tertiary, black.tertiary)
        assertEquals(pressBox.onSurface, black.onSurface)
        assertEquals(pressBox.onSurfaceVariant, black.onSurfaceVariant)
        assertEquals(pressBoxGame.winnerText, blackGame.winnerText)
        assertNotEquals(Color.Black, black.surfaceContainerLow)   // cards still lift off the page
    }

    @Test fun liveClockGreenAndWinnerAmberInBoth() {
        render()
        assertEquals(LiveGreen, pressBoxGame.liveText)
        assertEquals(LiveGreen, blackGame.liveText)
        assertEquals(Color(0xFFF2B33D), pressBoxGame.winnerText)
    }

    @Test fun everyFontLoadsWithTabularFigures() {
        val fonts = com.scorecheck.app.data.AppFont.entries
        val seen = mutableMapOf<com.scorecheck.app.data.AppFont, androidx.compose.material3.Typography>()
        compose.setContent {
            fonts.forEach { font -> ScorecastTheme(ThemeMode.PRESS_BOX, font) { seen[font] = MaterialTheme.typography } }
        }
        compose.waitForIdle()
        for (font in fonts) {
            val t = seen.getValue(font)
            val expected = com.scorecheck.app.ui.theme.fontFamilyOf(font)
            if (expected != null) assertEquals(font.name, expected, t.bodyLarge.fontFamily)
            assertEquals("tnum", t.titleMedium.fontFeatureSettings)
        }
    }
}
