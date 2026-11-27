package com.scorecheck.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Fallback palette (a turf-green seed) for devices older than Android 12, which have no wallpaper colors.
private val LightColors = lightColorScheme(
    primary = Color(0xFF2B6A46), onPrimary = Color.White,
    primaryContainer = Color(0xFFB0F1C3), onPrimaryContainer = Color(0xFF002111),
    secondary = Color(0xFF4F6354), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1E8D5), onSecondaryContainer = Color(0xFF0C1F13),
    tertiary = Color(0xFF3B6470), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFBEEAF7), onTertiaryContainer = Color(0xFF001F26),
    error = Color(0xFFBA1A1A), errorContainer = Color(0xFFFFDAD6),
    background = Color(0xFFF6FBF4), onBackground = Color(0xFF171D18),
    surface = Color(0xFFF6FBF4), onSurface = Color(0xFF171D18),
    surfaceVariant = Color(0xFFDCE5DB), onSurfaceVariant = Color(0xFF414942),
    outline = Color(0xFF717971),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF95D5A8), onPrimary = Color(0xFF00391F),
    primaryContainer = Color(0xFF0F5130), onPrimaryContainer = Color(0xFFB0F1C3),
    secondary = Color(0xFFB5CCB9), onSecondary = Color(0xFF213527),
    secondaryContainer = Color(0xFF374B3D), onSecondaryContainer = Color(0xFFD1E8D5),
    tertiary = Color(0xFFA3CDDB), onTertiary = Color(0xFF033640),
    tertiaryContainer = Color(0xFF214C57), onTertiaryContainer = Color(0xFFBEEAF7),
    error = Color(0xFFFFB4AB), errorContainer = Color(0xFF93000A),
    background = Color(0xFF0F1511), onBackground = Color(0xFFDFE4DD),
    surface = Color(0xFF0F1511), onSurface = Color(0xFFDFE4DD),
    surfaceVariant = Color(0xFF414942), onSurfaceVariant = Color(0xFFC0C9C0),
    outline = Color(0xFF8A938A),
)

/** Material 3 theme that follows the wallpaper (Material You) on Android 12+. */
@Composable
fun ScorecheckTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}
