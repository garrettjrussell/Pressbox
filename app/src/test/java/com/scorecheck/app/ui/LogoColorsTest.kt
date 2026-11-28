package com.scorecheck.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.scorecheck.app.ui.components.LogoColors
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogoColorsTest {
    @Test fun gradientIsDarkEnoughForWhiteText() {
        val g = LogoColors.fromSwatches(vibrant = 0xFFFF7A1A.toInt(), darkVibrant = 0xFF0021A5.toInt(), muted = null, darkMuted = null, dominant = null)!!
        assertTrue(g.start.luminance() < 0.2f)
        assertTrue(g.end.luminance() < g.start.luminance())
        // Keeps the logo's hue: orange stays reddish, not grey.
        assertTrue(g.start.red > g.start.blue)
    }

    @Test fun fallsBackThroughSwatches() {
        val g = LogoColors.fromSwatches(vibrant = null, darkVibrant = null, muted = 0xFF2E7D32.toInt(), darkMuted = null, dominant = null)!!
        assertTrue(g.start.green > g.start.red)
        assertNull(LogoColors.fromSwatches(null, null, null, null, null))
    }
}
