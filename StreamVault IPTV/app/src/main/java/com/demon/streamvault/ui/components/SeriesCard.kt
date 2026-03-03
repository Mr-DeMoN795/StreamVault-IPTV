package com.demon.streamvault.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.util.Log
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.demon.streamvault.data.model.MediaItemEntity
import com.demon.streamvault.ui.util.tvFocusableCard
import com.demon.streamvault.ui.util.PerfFlags
import com.demon.streamvault.ui.util.isTvMode

@Composable
fun SeriesCard(
    series: MediaItemEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFavoriteClick: (() -> Unit)? = null
) {
    val isTv = isTvMode()
    val cardWidth = if (isTv) 200.dp else 140.dp
    val cardHeight = if (isTv) 280.dp else 200.dp
    Column(
        modifier = modifier
            .width(cardWidth)
            .tvFocusableCard(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val ctx = LocalContext.current
        val isLowSpec = remember(ctx) { PerfFlags.isLowSpecDevice(ctx) }
        val density = LocalDensity.current
        val posterW = remember(density, cardWidth) { with(density) { cardWidth.roundToPx() } }
        val posterH = remember(density, cardHeight) { with(density) { cardHeight.roundToPx() } }
        // Series poster
        ElevatedCard(
            modifier = Modifier
                .width(cardWidth)
                .height(cardHeight),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (!series.poster.isNullOrBlank()) {
                    val posterUrl = series.poster
                    AsyncImage(
                        model = ImageRequest.Builder(ctx)
                            .data(posterUrl)
                            .size(posterW, posterH)
                            .crossfade(!isLowSpec)
                            .allowRgb565(isLowSpec)
                            .error(android.R.drawable.ic_menu_report_image)
                            .placeholder(android.R.drawable.ic_menu_gallery)
                            .listener(
                                onError = { _, result ->
                                    Log.w(
                                        "IMG_LOAD",
                                        "Series poster failed: title='${series.title}' url='$posterUrl' error='${result.throwable?.message}'"
                                    )
                                }
                            )
                            .build(),
                        contentDescription = series.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        text = series.title.take(1).uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (onFavoriteClick != null) {
                    IconButton(
                        onClick = onFavoriteClick,
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Icon(
                            imageVector = if (series.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (series.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        // Series name - ALWAYS show name even if image fails (critical for debugging)
        Text(
            text = series.title,
            style = if (isTv) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
