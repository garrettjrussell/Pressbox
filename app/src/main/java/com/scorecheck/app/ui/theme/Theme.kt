package com.scorecheck.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.materialkolor.dynamicColorScheme
import com.scorecheck.app.data.ThemeMode

/** Accent seed: UF Blue, matching the app icon. Accents are generated as a Material 3 tonal palette. */
private val AccentSeed = Color(0xFF0021A5)

/**
 * The app's Material 3 theme. Two modes, both dark:
 *  - [ThemeMode.DARK]: deep neutral charcoal.
 *  - [ThemeMode.BLACK]: true black for OLED screens.
 * Main text is pure white and secondary text neutral gray; only accents carry color.
 */
@Composable
fun ScorecheckTheme(
    mode: ThemeMode = ThemeMode.DEFAULT,
    content: @Composable () -> Unit,
) {
    val colorScheme = remember(mode) {
        val base = dynamicColorScheme(seedColor = AccentSeed, isDark = true, isAmoled = false)
            .copy(onBackground = Color.White, onSurface = Color.White, onSurfaceVariant = Color(0xFFC2C2C2))
        when (mode) {
            ThemeMode.DARK -> base.toDark()
            ThemeMode.BLACK -> base.toBlack()
        }
    }
    val gameColors = remember(mode) { gameColorsFor(mode) }
    MaterialTheme(colorScheme = colorScheme) {
        CompositionLocalProvider(LocalGameColors provides gameColors, content = content)
    }
}

/** Dark: neutral (untinted) charcoal surfaces, darker than Material's default dark gray. */
private fun ColorScheme.toDark(): ColorScheme = copy(
    background = Color(0xFF101010),
    surface = Color(0xFF101010),
    surfaceDim = Color(0xFF101010),
    surfaceContainerLowest = Color(0xFF0B0B0B),
    surfaceContainerLow = Color(0xFF1A1A1A),
    surfaceContainer = Color(0xFF1E1E1E),
    surfaceContainerHigh = Color(0xFF252525),
    surfaceContainerHighest = Color(0xFF2C2C2C),
    surfaceBright = Color(0xFF333333),
    surfaceVariant = Color(0xFF2C2C2C),
    inverseOnSurface = Color(0xFF101010),
)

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
    surfaceVariant = Color(0xFF282828),
    inverseOnSurface = Color.Black,
)

/**
 * Fixed game-state colors, independent of the accent: live cards are blue with a bright green
 * clock, finished games are red.
 */
@Immutable
data class GameColors(val liveContainer: Color, val liveText: Color, val finalContainer: Color)

/** Bright green for the live clock/quarter and live dot. */
val LiveGreen = Color(0xFF4ADE80)

val LocalGameColors = staticCompositionLocalOf { gameColorsFor(ThemeMode.DEFAULT) }

/** The finished-game red, softened by blending ~55% of it into the background (kept solid, not
 *  translucent, so card elevation shadows don't show through). */
private val FinalRed = Color(0xFFC62828)
private const val FINAL_RED_STRENGTH = 0.55f

private fun gameColorsFor(mode: ThemeMode) = when (mode) {
    ThemeMode.BLACK -> GameColors(
        liveContainer = Color(0xFF0B2A52),
        liveText = LiveGreen,
        finalContainer = FinalRed.copy(alpha = FINAL_RED_STRENGTH).compositeOver(Color.Black),
    )
    ThemeMode.DARK -> GameColors(
        liveContainer = Color(0xFF133A6B),
        liveText = LiveGreen,
        finalContainer = FinalRed.copy(alpha = FINAL_RED_STRENGTH).compositeOver(Color(0xFF101010)),
    )
}
