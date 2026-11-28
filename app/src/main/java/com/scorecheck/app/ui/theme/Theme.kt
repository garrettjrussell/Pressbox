package com.scorecheck.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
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
fun ScorecastTheme(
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
            ThemeMode.PRESS_BOX -> pressBoxScheme(base)
        }
    }
    val gameColors = remember(mode) { gameColorsFor(mode) }
    // Press Box sets every score in tabular figures so numbers don't shift as they change.
    val typography = remember(mode) { if (mode == ThemeMode.PRESS_BOX) tabularTypography() else Typography() }
    MaterialTheme(colorScheme = colorScheme, typography = typography) {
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

/*
 * Press Box, designed with unslop by Damir Sokolovsky (@heydamir, CC BY 4.0).
 * Direction: live and final scores read in quick glances during games; steady, exact, a little
 * floodlit; the world is a stadium press box at night. Graphite surfaces with no tint, three text
 * roles, and one accent, scoreboard amber, kept for the winner, the favorite star and the live
 * "lamp" edge on game cards. The rich colour belongs to the moments: the gamecast field and the
 * team-colour wash in the game pop-up.
 */
internal val PressBoxAmber = Color(0xFFF2B33D)
private val Graphite0 = Color(0xFF0F0F10)   // deepest
private val Graphite1 = Color(0xFF141415)   // page
private val Graphite2 = Color(0xFF19191B)   // cards
private val Graphite3 = Color(0xFF1E1E20)   // bars
private val Graphite4 = Color(0xFF232325)   // raised: inputs, selected chips
private val Graphite5 = Color(0xFF2A2A2D)
private val GraphiteText = Color(0xFFEDEDED)
private val GraphiteSecondary = Color(0xFFA1A1A6)
private val GraphiteMuted = Color(0xFF85858B)

private fun pressBoxScheme(base: ColorScheme): ColorScheme = base.copy(
    // Off-white is the primary: headings, the selected tab and filled buttons stay quiet,
    // and the amber accent is saved for the few places that matter.
    primary = GraphiteText,
    onPrimary = Graphite1,
    primaryContainer = Graphite5,
    onPrimaryContainer = GraphiteText,
    secondary = GraphiteSecondary,
    onSecondary = Graphite1,
    secondaryContainer = Graphite5,          // selected chips, nav-bar pill: a surface step, not a colour
    onSecondaryContainer = GraphiteText,
    tertiary = PressBoxAmber,                // favorite stars
    onTertiary = Graphite1,
    tertiaryContainer = PressBoxAmber.copy(alpha = 0.16f).compositeOver(Graphite1),
    onTertiaryContainer = GraphiteText,
    background = Graphite1,
    onBackground = GraphiteText,
    surface = Graphite1,
    onSurface = GraphiteText,
    onSurfaceVariant = GraphiteSecondary,
    surfaceDim = Graphite1,
    surfaceContainerLowest = Graphite0,
    surfaceContainerLow = Graphite2,
    surfaceContainer = Graphite3,
    surfaceContainerHigh = Graphite4,
    surfaceContainerHighest = Graphite5,
    surfaceBright = Color(0xFF303033),
    surfaceVariant = Graphite4,
    // Hairlines: primary text at about 8% and 16%.
    outline = GraphiteText.copy(alpha = 0.16f).compositeOver(Graphite1),
    outlineVariant = GraphiteText.copy(alpha = 0.08f).compositeOver(Graphite1),
    error = Color(0xFFE5484D),
    inverseSurface = GraphiteText,
    inverseOnSurface = Graphite1,
    inversePrimary = Graphite1,
    scrim = Color.Black,
)

/** Every text style with tabular figures ("tnum"), for Press Box. */
private fun tabularTypography(): Typography {
    val t = Typography()
    fun TextStyle.tnum() = copy(fontFeatureSettings = "tnum")
    return t.copy(
        displayLarge = t.displayLarge.tnum(), displayMedium = t.displayMedium.tnum(), displaySmall = t.displaySmall.tnum(),
        headlineLarge = t.headlineLarge.tnum(), headlineMedium = t.headlineMedium.tnum(), headlineSmall = t.headlineSmall.tnum(),
        titleLarge = t.titleLarge.tnum(), titleMedium = t.titleMedium.tnum(), titleSmall = t.titleSmall.tnum(),
        bodyLarge = t.bodyLarge.tnum(), bodyMedium = t.bodyMedium.tnum(), bodySmall = t.bodySmall.tnum(),
        labelLarge = t.labelLarge.tnum(), labelMedium = t.labelMedium.tnum(), labelSmall = t.labelSmall.tnum(),
    )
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
 * clock, upcoming games light grey, finished games dark grey.
 */
@Immutable
data class GameColors(
    val liveContainer: Color,
    val liveText: Color,
    /** Finished games: dark grey. */
    val finalContainer: Color,
    /** Upcoming games: a lighter grey than finished ones. */
    val preContainer: Color = Color.Unspecified,
    /** Optional glassy top edge for game cards (Midnight only). */
    val cardEdge: Brush? = null,
    /** Winning team and score in finished games. */
    val winnerText: Color = WinnerYellow,
    /** Press Box: a thin "lamp" bar down the left edge of live cards, in place of a coloured fill. */
    val liveEdge: Color? = null,
)

/** Bright green for the live clock/quarter and live dot. */
val LiveGreen = Color(0xFF4ADE80)

/** Bright yellow for the winning team and its score in finished football games. */
val WinnerYellow = Color(0xFFFFEB3B)

val LocalGameColors = staticCompositionLocalOf { gameColorsFor(ThemeMode.DEFAULT) }

private fun gameColorsFor(mode: ThemeMode) = when (mode) {
    ThemeMode.BLACK -> GameColors(
        liveContainer = Color(0xFF0B2A52),
        liveText = LiveGreen,
        finalContainer = Color(0xFF141414),
        preContainer = Color(0xFF2A2A2A),
    )
    ThemeMode.DARK -> GameColors(
        liveContainer = Color(0xFF133A6B),
        liveText = LiveGreen,
        finalContainer = Color(0xFF1A1A1A),
        preContainer = Color(0xFF303030),
    )
    ThemeMode.PRESS_BOX -> GameColors(
        // Live cards sit one surface step up and carry the amber lamp; upcoming games are the
        // lighter grey and finished games the darker one, as in the other themes.
        liveContainer = Graphite4,
        liveText = Color(0xFF4CC38A),
        finalContainer = Graphite2,
        preContainer = Color(0xFF26262A),
        winnerText = PressBoxAmber,
        liveEdge = PressBoxAmber,
    )
    ThemeMode.MIDNIGHT -> GameColors(
        liveContainer = ElectricBlue.copy(alpha = 0.38f).compositeOver(MidnightBlack),
        liveText = LiveGreen,
        finalContainer = Color(0xFF14161E),
        preContainer = Color(0xFF282B38),
        // A light rim along the top that fades out: reads like frosted glass.
        cardEdge = Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.16f),
            0.5f to Color.White.copy(alpha = 0.04f),
            1f to Color.White.copy(alpha = 0.02f),
        ),
    )
}
