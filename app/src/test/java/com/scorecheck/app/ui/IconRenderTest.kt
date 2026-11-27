package com.scorecheck.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.scorecheck.app.R
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the launcher icon (full color and themed/monochrome) to build/screenshots for review. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class IconRenderTest {
    @Test fun renderIcon() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val icon = ContextCompat.getDrawable(ctx, R.mipmap.ic_launcher) as AdaptiveIconDrawable
        val size = 432
        val out = Bitmap.createBitmap(size * 3 + 80, size + 40, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.rgb(230, 230, 230))
        // 1) masked icon as a launcher shows it
        icon.setBounds(20, 20, 20 + size, 20 + size)
        icon.draw(canvas)
        // 2) full unmasked layers, to check nothing sits outside the safe zone
        canvas.save(); canvas.translate((size + 40).toFloat(), 20f)
        icon.background.setBounds(0, 0, size, size); icon.background.draw(canvas)
        icon.foreground.setBounds(0, 0, size, size); icon.foreground.draw(canvas)
        canvas.restore()
        // 3) themed (monochrome) layer on a tinted circle
        canvas.save(); canvas.translate((size * 2 + 60).toFloat(), 20f)
        val paint = android.graphics.Paint().apply { color = Color.rgb(40, 50, 70); isAntiAlias = true }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        icon.monochrome!!.apply { setBounds(0, 0, size, size); setTint(Color.rgb(200, 220, 255)); draw(canvas) }
        canvas.restore()
        File("build/screenshots").mkdirs()
        File("build/screenshots/app_icon.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
