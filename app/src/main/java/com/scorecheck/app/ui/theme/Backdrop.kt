package com.scorecheck.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.scorecheck.app.data.ThemeMode

/** The app's background: the theme's flat page colour (graphite, or true black on OLED Black). */
@Composable
fun AppBackdrop(@Suppress("UNUSED_PARAMETER") mode: ThemeMode, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() }
}
