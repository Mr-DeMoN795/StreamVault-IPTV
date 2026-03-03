package com.demon.streamvault.ui.screen.livedetails

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.ServiceStatus
import com.demon.streamvault.player.PlayableSource
import com.demon.streamvault.player.PlayerController
import com.demon.streamvault.ui.components.Media3PlayerView
import com.demon.streamvault.ui.components.PlayerViewMode
import com.demon.streamvault.ui.navigation.Origin
import com.demon.streamvault.ui.navigation.handleBack
import com.demon.streamvault.ui.viewmodel.IptvViewModel
import com.demon.streamvault.ui.viewmodel.EpgViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.demon.streamvault.ui.util.PerfFlags
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveDetailsScreen(
    mediaItemId: Long,
    categoryId: Long? = null,
    navController: NavController,
    origin: Origin = Origin.HOME,
    viewModel: IptvViewModel = hiltViewModel(),
    epgViewModel: EpgViewModel = hiltViewModel(),
    controller: PlayerController = androidx.hilt.navigation.compose.hiltViewModel<com.demon.streamvault.ui.screen.player.PlayerControllerViewModel>().controller
) {
    val initialCategoryId = remember(mediaItemId, categoryId) {
        categoryId?.takeIf { it > 0 }
    }
    var selectedChannelId by remember(mediaItemId, initialCategoryId) {
        mutableStateOf(mediaItemId.takeIf { it > 0 })
    }

    val channel by selectedChannelId?.let { id ->
        viewModel.observeItem(id).collectAsState(initial = null)
    } ?: remember { mutableStateOf(null) }

    val effectiveCategoryId = initialCategoryId ?: channel?.categoryId
    val relatedChannels by effectiveCategoryId?.let { catId ->
        viewModel.observeItemsByCategory(ContentType.LIVE, catId).collectAsState(initial = emptyList())
    } ?: remember { mutableStateOf(emptyList()) }

    LaunchedEffect(relatedChannels, selectedChannelId) {
        if (selectedChannelId == null && relatedChannels.isNotEmpty()) {
            selectedChannelId = relatedChannels.first().uid
        }
    }

    val selectedService by viewModel.selectedService.collectAsState(initial = null)
    var backHandled by rememberSaveable { mutableStateOf(false) }

    // Per-channel EPG (loaded on open). This replaces the global EPG button.
    val epg by epgViewModel.epg.collectAsState()
    val epgLoading by epgViewModel.isLoading.collectAsState()
    val epgError by epgViewModel.error.collectAsState()
    var epgExpanded by remember { mutableStateOf(true) }

    // Save opened/selected live channel into History immediately.
    LaunchedEffect(channel?.uid) {
        val current = channel ?: return@LaunchedEffect
        viewModel.updateWatchProgress(current, position = 0L)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(channel?.title ?: "Live") },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (backHandled) return@IconButton
                            backHandled = true
                            handleBack(origin, navController)
                        }
                    ) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (channel != null) {
            val currentChannel = channel!!

            // Load EPG for this channel on open.
            LaunchedEffect(currentChannel.uid) {
                epgViewModel.selectChannel(currentChannel)
            }
            val isFav = currentChannel.isFavorite
            val canPlay = selectedService?.isEnabled == true && selectedService?.status == ServiceStatus.CONNECTED

            LaunchedEffect(canPlay) {
                if (!canPlay) controller.player.pause()
            }

            DisposableEffect(Unit) {
                onDispose {
                    // Stop preview audio when leaving the screen.
                    controller.player.pause()
                    controller.player.stop()
                    controller.release()
                }
            }

            val timeFmt = remember {
                DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
            }

            fun fmt(ms: Long?): String = ms?.let { timeFmt.format(Instant.ofEpochMilli(it)) } ?: "--:--"

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(12.dp)
            ) {
                // Left: related channel list
                Surface(
                    modifier = Modifier
                        .width(300.dp)
                        .fillMaxHeight()
                        .padding(end = 12.dp),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(relatedChannels, key = { it.uid }) { item ->
                            val isSelected = item.uid == currentChannel.uid
                            ListItem(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedChannelId = item.uid },
                                headlineContent = {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = "Tap to preview",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailingContent = {
                                    Icon(
                                        imageVector = if (item.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = null,
                                        tint = if (item.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                colors = ListItemDefaults.colors(
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.surface
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                            )
                        }
                    }
                }

                // Right: player preview + EPG
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val ctx = LocalContext.current
                    val isLowSpec = remember(ctx) { PerfFlags.isLowSpecDevice(ctx) }
                    val density = LocalDensity.current
                    val config = LocalConfiguration.current
                    val bannerW = remember(density, config) { with(density) { (config.screenWidthDp.dp - 360.dp).roundToPx() } }
                    val bannerH = remember(density) { with(density) { 260.dp.roundToPx() } }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.large
                    ) {
                        val sources by viewModel.observeSources(currentChannel.uid).collectAsState(initial = emptyList())
                        LaunchedEffect(currentChannel.uid, sources, canPlay) {
                            if (!canPlay) return@LaunchedEffect
                            if (sources.isEmpty()) return@LaunchedEffect
                            val playable = sources.map { source ->
                                PlayableSource(
                                    url = source.url,
                                    headers = decodeHeaders(source.headersJson),
                                    userAgent = source.userAgent
                                )
                            }
                            controller.setPlaylist(playable, currentChannel.title, autoPlay = true)
                        }
                        val hasSources = sources.isNotEmpty() && canPlay
                        Box(contentAlignment = Alignment.Center) {
                            if (hasSources) {
                                Media3PlayerView(
                                    player = controller.player,
                                    modifier = Modifier.fillMaxSize(),
                                    mode = PlayerViewMode.PREVIEW,
                                    resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                                )
                            } else if (!currentChannel.logo.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(ctx)
                                        .data(currentChannel.logo)
                                        .size(bannerW, bannerH)
                                        .crossfade(!isLowSpec)
                                        .allowRgb565(isLowSpec)
                                        .error(android.R.drawable.ic_menu_report_image)
                                        .placeholder(android.R.drawable.ic_menu_gallery)
                                        .build(),
                                    contentDescription = currentChannel.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    text = currentChannel.title.take(1).uppercase(),
                                    style = MaterialTheme.typography.displayLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { navController.navigate("player/${currentChannel.uid}?origin=${origin.name}") },
                            modifier = Modifier.weight(1f),
                            enabled = canPlay
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Play")
                        }
                        IconButton(onClick = { viewModel.toggleFavorite(currentChannel) }) {
                            Icon(
                                if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    ElevatedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "EPG",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { epgExpanded = !epgExpanded }) {
                                    Icon(
                                        if (epgExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null
                                    )
                                }
                            }

                            if (epgLoading) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Spacer(modifier = Modifier.height(10.dp))
                            }

                            if (epgExpanded) {
                                when {
                                    epgError != null -> {
                                        Text(
                                            text = epgError ?: "Failed to load EPG",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    epg.isEmpty() -> {
                                        Text(
                                            text = "No EPG available for this channel.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    else -> {
                                        val now = System.currentTimeMillis()
                                        val upcoming = epg
                                            .sortedBy { it.start }
                                            .filter { it.end >= now }
                                            .take(8)

                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            upcoming.forEach { item ->
                                                Column {
                                                    val start = fmt(item.start)
                                                    val end = fmt(item.end)
                                                    Text(
                                                        text = listOfNotNull(start.takeIf { it.isNotBlank() }, end.takeIf { it.isNotBlank() })
                                                            .joinToString(" - ")
                                                            .ifBlank { "Schedule" },
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = item.title.ifBlank { "(No title)" },
                                                        style = MaterialTheme.typography.bodyLarge
                                                    )
                                                    if (!item.description.isNullOrBlank()) {
                                                        Text(
                                                            text = item.description,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 2
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("Channel not found")
            }
        }
    }
}

private fun decodeHeaders(headersJson: String?): Map<String, String>? {
    if (headersJson.isNullOrBlank()) return null
    return runCatching {
        val obj = JSONObject(headersJson)
        obj.keys().asSequence().associateWith { key -> obj.optString(key) }
    }.getOrNull()
}


