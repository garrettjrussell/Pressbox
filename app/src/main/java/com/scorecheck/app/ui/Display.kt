package com.scorecheck.app.ui

import android.app.Activity
import android.os.Build
import android.view.Window
import androidx.compose.runtime.staticCompositionLocalOf

/** The activity's window, so dialogs can copy its display-mode (refresh rate) preference. */
val LocalActivityWindow = staticCompositionLocalOf<Window?> { null }

/**
 * Asks for the display's fastest refresh rate (e.g. 90/120 Hz) at the current resolution.
 * Without this, many phones keep apps at 60 Hz. The system can still lower it, e.g. in battery saver.
 */
fun Activity.requestHighestRefreshRate() {
    @Suppress("DEPRECATION")
    val display = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay) ?: return
    val current = display.mode
    val best = display.supportedModes
        .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
        .maxByOrNull { it.refreshRate } ?: return
    window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId }
}
