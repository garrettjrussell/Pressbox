package com.scorecheck.app.ui.components

import android.content.Context
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Two colours for an event card's background gradient, taken from its logo. */
@Immutable
data class LogoGradient(val start: Color, val end: Color)

/**
 * Derives a card gradient from a logo: its most vivid colour fading into a darker one, both pulled
 * toward black so white text stays readable. Computed once per logo (small decode, cached).
 */
object LogoColors {
    private val cache = LruCache<String, LogoGradient>(128)

    fun cached(url: String): LogoGradient? = cache.get(url)

    suspend fun load(context: Context, url: String): LogoGradient? = withContext(Dispatchers.Default) {
        cache.get(url)?.let { return@withContext it }
        val request = ImageRequest.Builder(context).data(url).size(96).allowHardware(false).build()
        val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult ?: return@withContext null
        val palette = Palette.from(result.image.toBitmap()).maximumColorCount(16).generate()
        fromSwatches(
            vibrant = palette.vibrantSwatch?.rgb,
            darkVibrant = palette.darkVibrantSwatch?.rgb,
            muted = palette.mutedSwatch?.rgb,
            darkMuted = palette.darkMutedSwatch?.rgb,
            dominant = palette.dominantSwatch?.rgb,
        )?.also { cache.put(url, it) }
    }

    /** Pure colour logic, separate from image loading so it can be tested. */
    internal fun fromSwatches(vibrant: Int?, darkVibrant: Int?, muted: Int?, darkMuted: Int?, dominant: Int?): LogoGradient? {
        val main = vibrant ?: dominant ?: muted ?: darkVibrant ?: return null
        val second = darkVibrant ?: darkMuted ?: muted ?: main
        return LogoGradient(
            start = lerp(Color(main), Color.Black, 0.45f),
            end = lerp(Color(second), Color.Black, 0.70f),
        )
    }
}

/** The gradient for [url], loading it in the background the first time. Null until known. */
@Composable
fun rememberLogoGradient(url: String?): LogoGradient? {
    val context = LocalContext.current
    var gradient by remember(url) { mutableStateOf(url?.let { LogoColors.cached(it) }) }
    LaunchedEffect(url) {
        if (url != null && gradient == null) gradient = runCatching { LogoColors.load(context, url) }.getOrNull()
    }
    return gradient
}
