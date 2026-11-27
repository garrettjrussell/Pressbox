package com.scorecheck.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.materialkolor.dynamicColorScheme
import com.scorecheck.app.data.ThemeColor
import com.scorecheck.app.data.ThemeMode

/** True when the device can pull colors from the wallpaper (Material You). */
val supportsWallpaperColors: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Material 3 theme. Colors come from the wallpaper (Android 12+) or from a seed color, expanded into
 * a full tonal scheme. [ThemeMode.BLACK] is dark mode with true-black surfaces for OLED screens.
 */
@Composable
fun ScorecheckTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    color: ThemeColor = ThemeColor.WALLPAPER,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.BLACK -> true
    }
    val black = mode == ThemeMode.BLACK
    val context = LocalContext.current
    val colorScheme = remember(dark, black, color, context) {
        val seed = color.seed
        val base = when {
            seed == null && supportsWallpaperColors ->
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            else -> dynamicColorScheme(seedColor = seed ?: ThemeColor.TURF.seed!!, isDark = dark, isAmoled = false)
        }
        val neutral = base.withNeutralText(dark)
        if (black) neutral.toBlack() else neutral
    }
    val gameColors = remember(dark, black) { gameColorsFor(dark, black) }
    MaterialTheme(colorScheme = colorScheme) {
        CompositionLocalProvider(LocalGameColors provides gameColors, content = content)
    }
}

/**
 * Card backgrounds by game state. These are fixed (not theme-tinted) so live and finished games
 * read the same way whatever accent color is chosen: live = blue, final = muted neutral gray.
 */
@Immutable
data class GameColors(val liveContainer: Color, val finalContainer: Color)

val LocalGameColors = staticCompositionLocalOf { gameColorsFor(dark = false, black = false) }

private fun gameColorsFor(dark: Boolean, black: Boolean) = when {
    black -> GameColors(liveContainer = Color(0xFF0B2A52), finalContainer = Color(0xFF2A2A2A))
    dark -> GameColors(liveContainer = Color(0xFF133A6B), finalContainer = Color(0xFF2B2B2B))
    else -> GameColors(liveContainer = Color(0xFFD3E3FD), finalContainer = Color(0xFFE6E6E6))
}

/**
 * Main text is neutral (pure white in dark/black, near-black in light) and secondary text is a
 * neutral gray, so only accents (primary, containers, indicators) carry the theme color.
 */
private fun ColorScheme.withNeutralText(dark: Boolean): ColorScheme =
    if (dark) {
        copy(onBackground = Color.White, onSurface = Color.White, onSurfaceVariant = Color(0xFFC2C2C2))
    } else {
        copy(onBackground = Color(0xFF1A1A1A), onSurface = Color(0xFF1A1A1A), onSurfaceVariant = Color(0xFF5E5E5E))
    }

/** OLED black: pure black background, with containers only slightly lifted so cards stay visible. */
private fun ColorScheme.toBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF121212),
    surfaceContainer = Color(0xFF181818),
    surfaceContainerHigh = Color(0xFF202020),
    surfaceContainerHighest = Color(0xFF282828),
    surfaceBright = Color(0xFF2E2E2E),
    inverseOnSurface = Color.Black,
)
