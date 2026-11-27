package com.scorecheck.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

private val ShadowColor = Color.Black.copy(alpha = 0.6f)

/**
 * A team logo with a drop shadow that follows the logo's outline: a dark, offset copy of the
 * same image is drawn underneath. Large logos (detail card) get a soft blurred shadow (Android 12+);
 * small list logos get a crisp offset shadow, which costs almost nothing while scrolling.
 */
@Composable
fun TeamLogo(url: String?, size: Dp, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val shift = (size.value * 0.05f).coerceIn(1f, 2.5f).dp
    Box(modifier.size(size)) {
        AsyncImage(
            model = url,
            contentDescription = null,
            colorFilter = ColorFilter.tint(ShadowColor, BlendMode.SrcIn),
            modifier = Modifier
                .size(size)
                .offset(x = shift * 0.6f, y = shift)
                .then(if (size >= 32.dp) Modifier.blur(shift, BlurredEdgeTreatment.Unbounded) else Modifier),
        )
        AsyncImage(model = url, contentDescription = contentDescription, modifier = Modifier.size(size))
    }
}

/**
 * Gives every text style a soft dark drop shadow for the content inside, so names, scores and
 * clocks stand out on the colored cards.
 */
@Composable
fun WithTextShadows(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val base = MaterialTheme.typography
    val typography = remember(base, density) {
        val shadow = with(density) {
            Shadow(color = ShadowColor, offset = Offset(0.5.dp.toPx(), 1.dp.toPx()), blurRadius = 2.5.dp.toPx())
        }
        base.withShadow(shadow)
    }
    MaterialTheme(typography = typography, content = content)
}

private fun Typography.withShadow(shadow: Shadow): Typography {
    fun TextStyle.s() = copy(shadow = shadow)
    return Typography(
        displayLarge = displayLarge.s(), displayMedium = displayMedium.s(), displaySmall = displaySmall.s(),
        headlineLarge = headlineLarge.s(), headlineMedium = headlineMedium.s(), headlineSmall = headlineSmall.s(),
        titleLarge = titleLarge.s(), titleMedium = titleMedium.s(), titleSmall = titleSmall.s(),
        bodyLarge = bodyLarge.s(), bodyMedium = bodyMedium.s(), bodySmall = bodySmall.s(),
        labelLarge = labelLarge.s(), labelMedium = labelMedium.s(), labelSmall = labelSmall.s(),
    )
}
