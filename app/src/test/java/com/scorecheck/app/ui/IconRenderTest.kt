package com.scorecheck.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import androidx.test.core.app.ApplicationProvider
import com.scorecheck.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The launcher icon is a classic round PNG (like most full-size round icons), not an adaptive icon,
 * so launchers show it at full size instead of shrinking it into their mask. Renders it for review.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "xxxhdpi")
class IconRenderTest {
    @Test fun roundIconWithTransparentCorners() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val icon = BitmapFactory.decodeResource(ctx.resources, R.mipmap.ic_launcher, BitmapFactory.Options().apply { inScaled = false })
        assertEquals(192, icon.width)
        assertEquals(0, Color.alpha(icon.getPixel(0, 0)))                 // corners see the wallpaper
        assertTrue(Color.alpha(icon.getPixel(96, 12)) == 255)              // the disc reaches near the edge
        val out = Bitmap.createBitmap(432 * 2 + 60, 452, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.rgb(120, 40, 60))                            // a wallpaper-ish backdrop
        canvas.drawBitmap(icon, null, Rect(20, 10, 452, 442), null)
        canvas.drawBitmap(icon, null, Rect(492, 154, 636, 298), null)       // about home-screen size
        File("build/screenshots").mkdirs()
        File("build/screenshots/app_icon.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
