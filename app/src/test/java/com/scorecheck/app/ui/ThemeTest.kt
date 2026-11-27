package com.scorecheck.app.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import com.scorecheck.app.data.ThemeColor
import com.scorecheck.app.data.ThemeMode
import com.scorecheck.app.ui.theme.ScorecheckTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThemeTest {
    @get:Rule val compose = createComposeRule()

    private fun schemeFor(mode: ThemeMode, color: ThemeColor): ColorScheme {
        lateinit var scheme: ColorScheme
        compose.setContent { ScorecheckTheme(mode, color) { scheme = MaterialTheme.colorScheme } }
        compose.waitForIdle()
        return scheme
    }

    @Test fun blackModeHasWhiteTextOnBlack() {
        val s = schemeFor(ThemeMode.BLACK, ThemeColor.CRIMSON)
        assertEquals(Color.White, s.onSurface)
        assertEquals(Color.White, s.onBackground)
        assertEquals(Color.Black, s.background)
    }

    @Test fun darkModeHasWhiteMainText() {
        assertEquals(Color.White, schemeFor(ThemeMode.DARK, ThemeColor.WALLPAPER).onSurface)
    }

    @Test fun colorOnlyChangesAccentsNotMainText() {
        lateinit var ocean: ColorScheme
        lateinit var crimson: ColorScheme
        compose.setContent {
            ScorecheckTheme(ThemeMode.LIGHT, ThemeColor.OCEAN) { ocean = MaterialTheme.colorScheme }
            ScorecheckTheme(ThemeMode.LIGHT, ThemeColor.CRIMSON) { crimson = MaterialTheme.colorScheme }
        }
        compose.waitForIdle()
        assertEquals(ocean.onSurface, crimson.onSurface)
        assertEquals(ocean.onSurfaceVariant, crimson.onSurfaceVariant)
        assertNotEquals(ocean.primary, crimson.primary)
    }
}
