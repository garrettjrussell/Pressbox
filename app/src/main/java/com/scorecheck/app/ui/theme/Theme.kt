package com.scorecheck.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.materialkolor.dynamicColorScheme
import com.scorecheck.app.data.ThemeMode

/** Accent seed: UF Blue, matching the app icon. Accents are generated as a Material 3 tonal palette. */
private val AccentSeed = Color(0xFF0021A5)

/**
 * The app's Material 3 theme. Three modes, all dark:
 *  - [ThemeMode.DARK]: deep neutral charcoal.
 *  - [ThemeMode.BLACK]: true black for OLED screens.
 *  - [ThemeMode.MIDNIGHT]: 60/30/10 Midnight Black / Electric Blue / Sunset Orange.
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
            // Favorite stars use `tertiary`; in Dark/Black they stay the accent blue.
            ThemeMode.DARK -> base.toDark().copy(tertiary = base.primary)
            ThemeMode.BLACK -> base.toBlack().copy(tertiary = base.primary)
            ThemeMode.MIDNIGHT -> midnightScheme(base)
        }
    }
    val gameColors = remember(mode) { gameColorsFor(mode) }
    MaterialTheme(colorScheme = colorScheme) {
        CompositionLocalProvider(LocalGameColors provides gameColors, content = content)
    }
}

// Midnight palette (60 / 30 / 10).
internal val MidnightBlack = Color(0xFF090A10)
internal val ElectricBlue = Color(0xFF2F6BFF)
internal val SunsetOrange = Color(0xFFFF7A1A)

/** Lift the midnight base slightly with a touch of the blue so cards and bars stay visible. */
private fun midnightLift(amount: Float) = ElectricBlue.copy(alpha = amount).compositeOver(MidnightBlack)

/** Midnight: Midnight Black surfaces, Electric Blue as the main accent, Sunset Orange for highlights. */
private fun midnightScheme(base: ColorScheme): ColorScheme = base.copy(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = midnightLift(0.35f),
    onPrimaryContainer = Color.White,
    secondary = ElectricBlue,
    onSecondary = Color.White,
    secondaryContainer = midnightLift(0.30f),   // selected chips, nav-bar pill
    onSecondaryContainer = Color.White,
    tertiary = SunsetOrange,                    // favorite stars and small highlights
    onTertiary = Color.Black,
    tertiaryContainer = SunsetOrange.copy(alpha = 0.30f).compositeOver(MidnightBlack),
    onTertiaryContainer = Color.White,
    background = MidnightBlack,
    surface = MidnightBlack,
    surfaceDim = MidnightBlack,
    surfaceContainerLowest = Color(0xFF05060A),
    surfaceContainerLow = midnightLift(0.06f),  // game cards
    surfaceContainer = midnightLift(0.08f),     // top and bottom bars
    surfaceContainerHigh = midnightLift(0.11f),
    surfaceContainerHighest = midnightLift(0.14f),
    surfaceBright = midnightLift(0.18f),
    surfaceVariant = midnightLift(0.14f),
    outline = Color(0xFF4A5170),
    outlineVariant = Color(0xFF262B40),
    inverseOnSurface = MidnightBlack,
)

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
data class GameColors(
    val liveContainer: Color,
    val liveText: Color,
    val finalContainer: Color,
    /** Optional glassy top edge for game cards (Midnight only). */
    val cardEdge: Brush? = null,
    /** Finished disc golf tournaments (green, softened like the finished-game red). */
    val finishedEventContainer: Color = Color.Unspecified,
)

/** Bright green for the live clock/quarter and live dot. */
val LiveGreen = Color(0xFF4ADE80)

val LocalGameColors = staticCompositionLocalOf { gameColorsFor(ThemeMode.DEFAULT) }

/** Finished tournaments: a green at the same softened strength as the finished-game red. */
private val FinishedGreen = Color(0xFF2E7D32)

/** The finished-game red, softened by blending ~55% of it into the background (kept solid, not
 *  translucent, so card elevation shadows don't show through). */
private val FinalRed = Color(0xFFC62828)
private const val FINAL_RED_STRENGTH = 0.55f

private fun gameColorsFor(mode: ThemeMode) = when (mode) {
    ThemeMode.BLACK -> GameColors(
        liveContainer = Color(0xFF0B2A52),
        liveText = LiveGreen,
        finalContainer = FinalRed.copy(alpha = FINAL_RED_STRENGTH).compositeOver(Color.Black),
        finishedEventContainer = FinishedGreen.copy(alpha = FINAL_RED_STRENGTH).compositeOver(Color.Black),
    )
    ThemeMode.DARK -> GameColors(
        liveContainer = Color(0xFF133A6B),
        liveText = LiveGreen,
        finalContainer = FinalRed.copy(alpha = FINAL_RED_STRENGTH).compositeOver(Color(0xFF101010)),
        finishedEventContainer = FinishedGreen.copy(alpha = FINAL_RED_STRENGTH).compositeOver(Color(0xFF101010)),
    )
    ThemeMode.MIDNIGHT -> GameColors(
        liveContainer = ElectricBlue.copy(alpha = 0.38f).compositeOver(MidnightBlack),
        liveText = LiveGreen,
        finalContainer = FinalRed.copy(alpha = FINAL_RED_STRENGTH).compositeOver(MidnightBlack),
        finishedEventContainer = FinishedGreen.copy(alpha = FINAL_RED_STRENGTH).compositeOver(MidnightBlack),
        // A light rim along the top that fades out: reads like frosted glass.
        cardEdge = Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.16f),
            0.5f to Color.White.copy(alpha = 0.04f),
            1f to Color.White.copy(alpha = 0.02f),
        ),
    )
}
