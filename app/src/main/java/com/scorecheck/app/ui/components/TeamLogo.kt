package com.scorecheck.app.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage

/** A team logo loaded from ESPN. */
@Composable
fun TeamLogo(url: String?, size: Dp, modifier: Modifier = Modifier, contentDescription: String? = null) {
    AsyncImage(model = url, contentDescription = contentDescription, modifier = modifier.size(size))
}
