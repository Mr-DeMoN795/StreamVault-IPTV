package com.demon.streamvault.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.demon.streamvault.ui.util.WikipediaClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.demon.streamvault.ui.util.PerfFlags

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CastSection(
    castCsv: String?,
    modifier: Modifier = Modifier
) {
    val cast = remember(castCsv) {
        parseCastNames(castCsv)
    }

    if (cast.isEmpty()) return

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Cast",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        var selectedActor by remember { mutableStateOf<String?>(null) }

        // Show ALL actors (wrap to multiple rows) instead of a horizontal row that looks "cut off".
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            cast.forEach { actorName ->
                CastChip(
                    name = actorName,
                    onClick = { selectedActor = actorName }
                )
            }
        }

        if (selectedActor != null) {
            ActorDialog(
                name = selectedActor!!,
                onDismiss = { selectedActor = null }
            )
        }
    }
}

private fun parseCastNames(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()

    // Providers vary a LOT: commas, pipes, Arabic comma, newlines, slashes...
    val parts = raw.split(Regex("[,|\n/]|،"))
        .map { normalizeActorName(it) }
        .filter { it.isNotBlank() }
        .distinct()

    // Some providers send absurdly long strings; keep it safe but "all" in normal cases.
    return parts.take(200)
}

private fun normalizeActorName(raw: String): String {
    val t = raw.trim()
    if (t.isBlank()) return ""

    // Common provider formats:
    // "Actor Name as Role" or "Actor Name (Role)" or "Actor Name - Role"
    // Use raw-string regex patterns so backslashes are not treated as Kotlin escapes.
    val withoutAs = t.split(Regex("""\s+as\s+""", RegexOption.IGNORE_CASE), limit = 2).first().trim()
    val withoutParens = withoutAs.replace(Regex("""\(.*?\)"""), "").trim()
    val withoutDashRole = withoutParens.split(Regex("""\s+-\s+"""), limit = 2).first().trim()

    // Remove trailing role separators like ":" if present
    return withoutDashRole.trim().trimEnd(':').trim()
}

@Composable
private fun CastChip(
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isLowSpec = remember(context) { PerfFlags.isLowSpecDevice(context) }
    val density = LocalDensity.current
    val thumbPx = remember(density) { with(density) { 76.dp.roundToPx() } }

    // Fetch thumbnail + bio. WikipediaClient is throttled + cached, so this won't overload network.
    val wiki by produceState<WikipediaClient.WikiSummary?>(initialValue = null, key1 = name, key2 = isLowSpec) {
        value = if (isLowSpec) {
            null
        } else {
            withContext(Dispatchers.IO) { WikipediaClient.fetchSummary("en", name) }
        }
    }
    val imageUrl = wiki?.thumbnail?.source?.replace("http://", "https://")

    Column(
        modifier = modifier
            .width(104.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.35f))
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(imageUrl)
                        .size(thumbPx, thumbPx)
                        .crossfade(!isLowSpec)
                        .allowRgb565(isLowSpec)
                        .error(android.R.drawable.ic_menu_report_image)
                        .placeholder(android.R.drawable.ic_menu_gallery)
                        .build(),
                    contentDescription = name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(
                    text = name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ActorDialog(
    name: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isLowSpec = remember(context) { PerfFlags.isLowSpecDevice(context) }
    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val dialogW = remember(density, config) { with(density) { config.screenWidthDp.dp.roundToPx() } }
    val dialogH = remember(density) { with(density) { 180.dp.roundToPx() } }

    val wiki by produceState<WikipediaClient.WikiSummary?>(initialValue = null, key1 = name) {
        value = withContext(Dispatchers.IO) { WikipediaClient.fetchSummary("en", name) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text(text = wiki?.title ?: name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val img = wiki?.thumbnail?.source?.replace("http://", "https://")
                if (!img.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(img)
                            .size(dialogW, dialogH)
                            .crossfade(!isLowSpec)
                            .allowRgb565(isLowSpec)
                            .error(android.R.drawable.ic_menu_report_image)
                            .placeholder(android.R.drawable.ic_menu_gallery)
                            .build(),
                        contentDescription = name,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop
                    )
                }

                val desc = wiki?.description?.takeIf { it.isNotBlank() }
                if (desc != null) {
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val extract = wiki?.extract?.takeIf { it.isNotBlank() }
                if (extract != null) {
                    Text(
                        text = extract,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Text(
                        text = "No biography available.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    )
}
