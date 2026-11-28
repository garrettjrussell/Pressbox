package com.scorecheck.app.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createComposeRule
import com.scorecheck.app.data.ThemeMode
import com.scorecheck.app.ui.theme.GameColors
import com.scorecheck.app.ui.theme.LiveGreen
import com.scorecheck.app.ui.theme.LocalGameColors
import com.scorecheck.app.ui.theme.ScorecheckTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThemeTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var dark: ColorScheme
    private lateinit var black: ColorScheme
    private lateinit var darkGame: GameColors
    private lateinit var blackGame: GameColors

    private fun render() {
        compose.setContent {
            ScorecheckTheme(ThemeMode.DARK) { dark = MaterialTheme.colorScheme; darkGame = LocalGameColors.current }
            ScorecheckTheme(ThemeMode.BLACK) { black = MaterialTheme.colorScheme; blackGame = LocalGameColors.current }
        }
        compose.waitForIdle()
    }

    @Test fun blackIsPureBlackWithWhiteText() {
        render()
        assertEquals(Color.Black, black.background)
        assertEquals(Color.White, black.onSurface)
    }

    @Test fun darkIsDeepCharcoalNotBlack() {
        render()
        assertNotEquals(Color.Black, dark.background)
        assertTrue("dark background is very dark", dark.background.luminance() < 0.01f)
        assertEquals(Color.White, dark.onSurface)
    }

    @Test fun midnightUsesTheThreePaletteColorsWithWhiteText() {
        lateinit var m: ColorScheme
        compose.setContent { ScorecheckTheme(ThemeMode.MIDNIGHT) { m = MaterialTheme.colorScheme } }
        compose.waitForIdle()
        assertEquals(Color(0xFF090A10), m.background)   // 60% Midnight Black
        assertEquals(Color(0xFF2F6BFF), m.primary)      // 30% Electric Blue
        assertEquals(Color(0xFFFF7A1A), m.tertiary)     // 10% Sunset Orange
        assertEquals(Color.White, m.onSurface)
    }

    @Test fun liveClockIsBrightGreenInBothModes() {
        render()
        assertEquals(LiveGreen, darkGame.liveText)
        assertEquals(LiveGreen, blackGame.liveText)
    }
}
