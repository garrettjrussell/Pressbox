package com.scorecheck.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.TextStyle
import com.scorecheck.app.R
import com.scorecheck.app.data.AppFont
import com.scorecheck.app.data.ThemeMode
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp

/*
 * Press Box, designed with unslop by Damir Sokolovsky (@heydamir, CC BY 4.0).
 * Direction: live and final scores read in quick glances during games; steady, exact, a little
 * floodlit; the world is a stadium press box at night. Graphite surfaces with no tint, three text
 * roles, and one accent, scoreboard amber, kept for the winner and the favorite star; live games
 * keep the app's blue cards. The rich colour belongs to the moments: the gamecast field and the
 * team-colour wash in the game pop-up.
 *
 * Two modes share all of that and differ only in the surfaces:
 *  - [ThemeMode.PRESS_BOX]: graphite greys.
 *  - [ThemeMode.BLACK]: the same theme on true black, for OLED screens.
 */
@Composable
fun ScorecastTheme(
    mode: ThemeMode = ThemeMode.DEFAULT,
    font: AppFont = AppFont.DEFAULT,
    /** Multiplies the phone's font size: every sp in the app, cards and gamecast included. */
    textScale: Float = com.scorecheck.app.data.SettingsStore.TEXT_SCALE_DEFAULT,
    /** Show all text in capitals. */
    allCaps: Boolean = false,
    /** Winners of finished games in bold. */
    boldWinners: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = remember(mode) { pressBoxScheme(surfacesFor(mode)) }
    val gameColors = remember(mode, boldWinners) { gameColorsFor(mode).copy(boldWinners = boldWinners) }
    // The chosen typeface, with every score in tabular figures so numbers don't shift.
    val typography = remember(font) { tabularTypography(fontFamilyOf(font), letterSpacingAdjust(font)) }
    val density = LocalDensity.current
    val scaled = remember(density, textScale) { Density(density.density, density.fontScale * textScale) }
    MaterialTheme(colorScheme = colorScheme, typography = typography) {
        CompositionLocalProvider(
            LocalGameColors provides gameColors,
            LocalDensity provides scaled,
            com.scorecheck.app.ui.components.LocalAllCaps provides allCaps,
            content = content,
        )
    }
}

internal val PressBoxAmber = Color(0xFFF2B33D)
private val GraphiteText = Color(0xFFEDEDED)
private val GraphiteSecondary = Color(0xFFA1A1A6)

/** The surface steps, deepest to most raised. Only these change between the two modes. */
private data class Surfaces(
    val deepest: Color,
    val page: Color,
    val card: Color,
    val bar: Color,
    val raised: Color,
    val raisedMore: Color,
    val bright: Color,
)

private fun surfacesFor(mode: ThemeMode) = when (mode) {
    ThemeMode.PRESS_BOX -> Surfaces(
        deepest = Color(0xFF0F0F10),
        page = Color(0xFF141415),
        card = Color(0xFF19191B),
        bar = Color(0xFF1E1E20),
        raised = Color(0xFF232325),
        raisedMore = Color(0xFF2A2A2D),
        bright = Color(0xFF303033),
    )
    // OLED: true black page, with the steps above it kept just far enough apart to read.
    ThemeMode.BLACK -> Surfaces(
        deepest = Color.Black,
        page = Color.Black,
        card = Color(0xFF111112),
        bar = Color(0xFF0B0B0C),
        raised = Color(0xFF1B1B1D),
        raisedMore = Color(0xFF232325),
        bright = Color(0xFF2A2A2D),
    )
}

private fun pressBoxScheme(s: Surfaces): ColorScheme = darkColorScheme(
    // Off-white is the primary: headings, the selected tab and filled buttons stay quiet,
    // and the amber accent is saved for the few places that matter.
    primary = GraphiteText,
    onPrimary = s.page,
    primaryContainer = s.raisedMore,
    onPrimaryContainer = GraphiteText,
    inversePrimary = s.page,
    secondary = GraphiteSecondary,
    onSecondary = s.page,
    secondaryContainer = s.raisedMore,       // selected chips, nav-bar pill: a surface step, not a colour
    onSecondaryContainer = GraphiteText,
    tertiary = PressBoxAmber,                // favorite stars
    onTertiary = s.page,
    tertiaryContainer = PressBoxAmber.copy(alpha = 0.16f).compositeOver(s.page),
    onTertiaryContainer = GraphiteText,
    background = s.page,
    onBackground = GraphiteText,
    surface = s.page,
    onSurface = GraphiteText,
    surfaceVariant = s.raised,
    onSurfaceVariant = GraphiteSecondary,
    surfaceTint = Color.Transparent,
    inverseSurface = GraphiteText,
    inverseOnSurface = s.page,
    error = Color(0xFFE5484D),
    onError = Color.White,
    errorContainer = Color(0xFFE5484D).copy(alpha = 0.2f).compositeOver(s.page),
    onErrorContainer = GraphiteText,
    // Hairlines: primary text at about 16% and 8%.
    outline = GraphiteText.copy(alpha = 0.16f).compositeOver(s.page),
    outlineVariant = GraphiteText.copy(alpha = 0.08f).compositeOver(s.page),
    scrim = Color.Black,
    surfaceBright = s.bright,
    surfaceDim = s.page,
    surfaceContainerLowest = s.deepest,
    surfaceContainerLow = s.card,
    surfaceContainer = s.bar,
    surfaceContainerHigh = s.raised,
    surfaceContainerHighest = s.raisedMore,
)

/** The bundled font files for each choice; null = the system's Roboto. */
@OptIn(ExperimentalTextApi::class)
fun fontFamilyOf(font: AppFont): FontFamily? {
    // Variable fonts: one file, with the weight axis set per weight.
    fun variable(res: Int) = FontFamily(
        listOf(400, 500, 600, 700).map { w ->
            Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
        }
    )
    return when (font) {
        AppFont.ROBOTO -> null
        AppFont.OSWALD -> variable(R.font.oswald)
        AppFont.BARLOW -> FontFamily(
            Font(R.font.barlow_semi_condensed_400, FontWeight.Normal),
            Font(R.font.barlow_semi_condensed_500, FontWeight.Medium),
            Font(R.font.barlow_semi_condensed_600, FontWeight.SemiBold),
            Font(R.font.barlow_semi_condensed_700, FontWeight.Bold),
        )
        AppFont.CHAKRA -> FontFamily(
            Font(R.font.chakra_petch_400, FontWeight.Normal),
            Font(R.font.chakra_petch_500, FontWeight.Medium),
            Font(R.font.chakra_petch_600, FontWeight.SemiBold),
            Font(R.font.chakra_petch_700, FontWeight.Bold),
        )
        AppFont.EXO -> variable(R.font.exo2)
        AppFont.KANIT -> FontFamily(
            Font(R.font.kanit_400, FontWeight.Normal),
            Font(R.font.kanit_500, FontWeight.Medium),
            Font(R.font.kanit_600, FontWeight.SemiBold),
            Font(R.font.kanit_700, FontWeight.Bold),
        )
        // No medium weight: 500 uses the semibold file.
        AppFont.TITILLIUM -> FontFamily(
            Font(R.font.titillium_web_400, FontWeight.Normal),
            Font(R.font.titillium_web_600, FontWeight.Medium),
            Font(R.font.titillium_web_600, FontWeight.SemiBold),
            Font(R.font.titillium_web_700, FontWeight.Bold),
        )
        // Capitals only, in one weight; heavier styles use the same file.
        AppFont.BEBAS -> FontFamily(Font(R.font.bebas_neue, FontWeight.Normal))
    }
}

/** Per-font tracking tweak, in sp, added to every style's letter spacing. */
private fun letterSpacingAdjust(font: AppFont): Float = when (font) {
    AppFont.CHAKRA -> -0.45f        // Chakra Petch sets wide; pull it in a little
    else -> 0f
}

/** Every text style in [family] (or the default), with tabular figures ("tnum"). */
private fun tabularTypography(family: FontFamily?, trackingSp: Float = 0f): Typography {
    val t = Typography()
    fun TextStyle.tnum() = copy(
        fontFeatureSettings = "tnum",
        fontFamily = family ?: fontFamily,
        letterSpacing = if (trackingSp == 0f || letterSpacing == androidx.compose.ui.unit.TextUnit.Unspecified) letterSpacing
            else (letterSpacing.value + trackingSp).sp,
    )
    return t.copy(
        displayLarge = t.displayLarge.tnum(), displayMedium = t.displayMedium.tnum(), displaySmall = t.displaySmall.tnum(),
        headlineLarge = t.headlineLarge.tnum(), headlineMedium = t.headlineMedium.tnum(), headlineSmall = t.headlineSmall.tnum(),
        titleLarge = t.titleLarge.tnum(), titleMedium = t.titleMedium.tnum(), titleSmall = t.titleSmall.tnum(),
        bodyLarge = t.bodyLarge.tnum(), bodyMedium = t.bodyMedium.tnum(), bodySmall = t.bodySmall.tnum(),
        labelLarge = t.labelLarge.tnum(), labelMedium = t.labelMedium.tnum(), labelSmall = t.labelSmall.tnum(),
    )
}

/** Game-state colors: live cards blue with a green clock, upcoming lighter grey, finished darker grey. */
@Immutable
data class GameColors(
    val liveContainer: Color,
    val liveText: Color,
    /** Finished games: dark grey. */
    val finalContainer: Color,
    /** Upcoming games: a lighter grey than finished ones. */
    val preContainer: Color,
    /** Winning team and score in finished games. */
    val winnerText: Color = PressBoxAmber,
    /** Set from Settings: winners also in bold. */
    val boldWinners: Boolean = false,
)

/** The live clock and live dot. */
val LiveGreen = Color(0xFF4CC38A)

val LocalGameColors = staticCompositionLocalOf { gameColorsFor(ThemeMode.DEFAULT) }

private fun gameColorsFor(mode: ThemeMode) = when (mode) {
    ThemeMode.PRESS_BOX -> GameColors(
        // A deep, slightly muted blue that sits with the graphite.
        liveContainer = Color(0xFF16345E),
        liveText = LiveGreen,
        finalContainer = Color(0xFF19191B),
        preContainer = Color(0xFF26262A),
    )
    ThemeMode.BLACK -> GameColors(
        liveContainer = Color(0xFF102A4E),
        liveText = LiveGreen,
        finalContainer = Color(0xFF111112),
        preContainer = Color(0xFF1F1F22),
    )
}
