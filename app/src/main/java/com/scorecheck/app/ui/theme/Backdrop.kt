package com.scorecheck.app.ui.theme

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import com.scorecheck.app.data.ThemeMode
import kotlin.random.Random

/**
 * The app's background. Dark and Black are flat. Midnight adds subtle texture: two soft color glows
 * (Electric Blue top-left, Sunset Orange bottom-right) and a fine film-grain layer. It's drawn once
 * behind everything, so scrolling content over it costs no extra work.
 */
@Composable
fun AppBackdrop(mode: ThemeMode, content: @Composable () -> Unit) {
    if (mode != ThemeMode.MIDNIGHT) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() }
        return
    }
    val grain = remember {
        ShaderBrush(ImageShader(grainTile().asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
    }
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(MidnightBlack)
                drawRect(
                    Brush.radialGradient(
                        listOf(ElectricBlue.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(size.width * 0.08f, size.height * 0.04f),
                        radius = size.maxDimension * 0.65f,
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(SunsetOrange.copy(alpha = 0.09f), Color.Transparent),
                        center = Offset(size.width * 0.95f, size.height * 0.9f),
                        radius = size.maxDimension * 0.55f,
                    )
                )
                drawRect(grain)
            },
    ) { content() }
}

/** A small tile of faint random light/dark specks, repeated across the screen as film grain. */
private fun grainTile(size: Int = 160): Bitmap {
    val random = Random(7)
    val pixels = IntArray(size * size) {
        val light = random.nextBoolean()
        val alpha = random.nextInt(0, 14)          // 0..5% opacity: felt more than seen
        val c = if (light) 255 else 0
        (alpha shl 24) or (c shl 16) or (c shl 8) or c
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}
