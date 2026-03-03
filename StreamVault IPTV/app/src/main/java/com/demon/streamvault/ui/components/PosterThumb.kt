package com.demon.streamvault.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.demon.streamvault.ui.util.PerfFlags

/**
 * Small poster thumbnail with a safe text fallback.
 */
@Composable
fun PosterThumb(
    url: String?,
    fallbackText: String,
    modifier: Modifier = Modifier,
    thumbWidth: Dp = 120.dp,
    thumbHeight: Dp = 170.dp
) {
    val ctx = LocalContext.current
    val isLowSpec = remember(ctx) { PerfFlags.isLowSpecDevice(ctx) }
    val density = LocalDensity.current
    val posterW = remember(density, thumbWidth) { with(density) { thumbWidth.roundToPx() } }
    val posterH = remember(density, thumbHeight) { with(density) { thumbHeight.roundToPx() } }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (!url.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(ctx)
                        .data(url)
                        .size(posterW, posterH)
                        .crossfade(!isLowSpec)
                        .allowRgb565(isLowSpec)
                        .error(android.R.drawable.ic_menu_report_image)
                        .placeholder(android.R.drawable.ic_menu_gallery)
                        .build(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(
                    text = fallbackText.take(1).uppercase(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
