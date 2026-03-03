package com.demon.streamvault.ui.screen.seriesdetails

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.os.Build
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.demon.streamvault.R
import com.demon.streamvault.data.model.MediaItemEntity
import com.demon.streamvault.data.model.ServiceStatus
import com.demon.streamvault.ui.navigation.Origin
import com.demon.streamvault.ui.navigation.handleBack
import com.demon.streamvault.ui.util.PerfFlags
import com.demon.streamvault.ui.viewmodel.IptvViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesDetailsScreen(
    mediaItemId: Long,
    navController: NavController,
    origin: Origin = Origin.HOME,
    viewModel: IptvViewModel = hiltViewModel()
) {
    val series by viewModel.observeItem(mediaItemId).collectAsState(initial = null)
    val episodes by viewModel.observeEpisodes(mediaItemId).collectAsState(initial = emptyList())
    val isDownloadUnlocked by viewModel.downloadUnlocked.collectAsState(initial = false)
    val selectedService by viewModel.selectedService.collectAsState(initial = null)
    var backHandled by rememberSaveable { mutableStateOf(false) }
    val ctx = LocalContext.current
    var pendingSeasonDownload by remember { mutableStateOf<List<MediaItemEntity>>(emptyList()) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val list = pendingSeasonDownload
            if (list.isNotEmpty()) {
                viewModel.enqueueEpisodeDownloads(series!!, list)
                android.widget.Toast.makeText(ctx, ctx.getString(R.string.download_started), android.widget.Toast.LENGTH_SHORT).show()
            }
        } else {
            android.widget.Toast.makeText(ctx, ctx.getString(R.string.storage_permission_denied), android.widget.Toast.LENGTH_SHORT).show()
        }
        pendingSeasonDownload = emptyList()
    }

    val episodesBySeason = remember(episodes) { episodes.groupBy { it.season ?: 1 } }
    val sortedSeasons = remember(episodesBySeason) { episodesBySeason.keys.sorted() }
    var selectedSeason by remember(sortedSeasons) { mutableStateOf(sortedSeasons.firstOrNull() ?: 1) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.series_details_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (backHandled) return@IconButton
                            backHandled = true
                            handleBack(origin, navController)
                        }
                    ) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                }
            )
        }
    ) { padding ->
        if (series == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.series_not_found))
            }
            return@Scaffold
        }

        val currentSeries = series!!
        val canPlay = selectedService?.isEnabled == true && selectedService?.status == ServiceStatus.CONNECTED

        LaunchedEffect(currentSeries.uid) {
            if (episodes.isEmpty()) {
                viewModel.refreshEpisodesForSeries(currentSeries)
            }
        }

        var showTrailer by remember { mutableStateOf(false) }
        var showImdb by remember { mutableStateOf(false) }
        val trailerUrl = "https://www.youtube.com/results?search_query=" +
            java.net.URLEncoder.encode("${currentSeries.title} trailer", "UTF-8")

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            item {
                val isLowSpec = remember(ctx) { PerfFlags.isLowSpecDevice(ctx) }
                val density = LocalDensity.current
                val posterW = remember(density) { with(density) { 120.dp.roundToPx() } }
                val posterH = remember(density) { with(density) { 170.dp.roundToPx() } }
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Surface(
                            modifier = Modifier.size(width = 120.dp, height = 170.dp),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            if (!currentSeries.poster.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(ctx)
                                        .data(currentSeries.poster)
                                        .size(posterW, posterH)
                                        .crossfade(!isLowSpec)
                                        .allowRgb565(isLowSpec)
                                        .error(android.R.drawable.ic_menu_report_image)
                                        .placeholder(android.R.drawable.ic_menu_gallery)
                                        .build(),
                                    contentDescription = currentSeries.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(text = currentSeries.title, style = MaterialTheme.typography.headlineSmall, maxLines = 2)

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                currentSeries.rating?.takeIf { it.isNotBlank() }?.let {
                                    InfoPill(stringResource(R.string.rating_value, it))
                                }
                                currentSeries.duration?.takeIf { it.isNotBlank() }?.let {
                                    InfoPill(it)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { showImdb = true },
                                    modifier = Modifier.height(42.dp)
                                ) { Text(stringResource(R.string.imdb)) }
                                Button(
                                    onClick = { showTrailer = true },
                                    modifier = Modifier.height(42.dp)
                                ) {
                                    Icon(Icons.Rounded.OndemandVideo, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.trailer))
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = {
                                val list = episodesBySeason[selectedSeason] ?: emptyList()
                                val first = list.firstOrNull()
                                if (first != null) {
                                    val start = first.playbackPosition.takeIf { it > 0L }
                                    val route = if (start != null) {
                                        "player/${first.uid}?origin=${origin.name}&startPositionMs=$start"
                                    } else {
                                        "player/${first.uid}?origin=${origin.name}"
                                    }
                                    navController.navigate(route)
                                } else {
                                    android.widget.Toast.makeText(
                                        ctx,
                                        ctx.getString(R.string.loading_episodes),
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                    viewModel.refreshEpisodesForSeries(currentSeries)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = canPlay
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.common_play))
                        }

                        if (isDownloadUnlocked) {
                            OutlinedButton(
                                onClick = {
                                    val list = episodesBySeason[selectedSeason] ?: emptyList()
                                    if (list.isEmpty()) {
                                        android.widget.Toast.makeText(ctx, ctx.getString(R.string.no_episodes_yet), android.widget.Toast.LENGTH_SHORT).show()
                                        return@OutlinedButton
                                    }
                                    val needsPermission = Build.VERSION.SDK_INT <= 28 &&
                                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                                    if (needsPermission) {
                                        pendingSeasonDownload = list
                                        permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                    } else {
                                        viewModel.enqueueEpisodeDownloads(currentSeries, list)
                                        android.widget.Toast.makeText(ctx, ctx.getString(R.string.download_started), android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.common_download))
                            }
                        }

                        IconButton(onClick = { viewModel.toggleFavorite(currentSeries) }) {
                            Icon(
                                if (currentSeries.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = stringResource(R.string.favorite),
                                tint = if (currentSeries.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!currentSeries.plot.isNullOrBlank()) {
                        Text(text = currentSeries.plot, style = MaterialTheme.typography.bodyMedium)
                    }

                    if (!canPlay) {
                        Text(
                            text = stringResource(R.string.connect_iptv_to_play),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (sortedSeasons.isNotEmpty()) {
                item {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(sortedSeasons, key = { it }) { season ->
                            val selected = season == selectedSeason
                            Button(
                                onClick = { selectedSeason = season },
                                enabled = !selected
                            ) {
                                Text(text = stringResource(R.string.season_value, season))
                            }
                        }
                    }
                }

                val seasonEpisodes = episodesBySeason[selectedSeason] ?: emptyList()
                items(seasonEpisodes, key = { it.uid }) { episode ->
                    EpisodeItem(
                        episode = episode,
                        showDownload = isDownloadUnlocked,
                        onClick = {
                            val start = episode.playbackPosition.takeIf { it > 0L }
                            val route = if (start != null) {
                                "player/${episode.uid}?origin=${origin.name}&startPositionMs=$start"
                            } else {
                                "player/${episode.uid}?origin=${origin.name}"
                            }
                            navController.navigate(route)
                        },
                        onDownloadClick = {
                            viewModel.enqueueEpisodeDownloads(currentSeries, listOf(episode))
                        }
                    )
                }
            }
        }

        if (showTrailer) {
            WebPopupDialog(
                url = trailerUrl,
                onDismiss = { showTrailer = false }
            )
        }
        if (showImdb) {
            ImdbPopupDialog(
                query = currentSeries.title,
                onDismiss = { showImdb = false }
            )
        }
    }
}

@Composable
private fun EpisodeItem(
    episode: MediaItemEntity,
    showDownload: Boolean,
    onClick: () -> Unit,
    onDownloadClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val label = "S${episode.season ?: 0}E${episode.episodeNum ?: 0}: ${episode.title}"
                Text(text = label, style = MaterialTheme.typography.titleMedium)
                if (!episode.plot.isNullOrBlank()) {
                    Text(
                        text = episode.plot,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (showDownload) {
                    IconButton(onClick = onDownloadClick) {
                        Icon(
                            Icons.Rounded.Download,
                            contentDescription = stringResource(R.string.common_download),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoPill(text: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 0.dp
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WebPopupDialog(
    url: String,
    onDismiss: () -> Unit
) {
    WebPopupDialogContent(
        url = url,
        onDismiss = onDismiss,
        loadingText = stringResource(R.string.loading),
        errorText = null
    )
}

@Composable
private fun ImdbPopupDialog(
    query: String,
    onDismiss: () -> Unit
) {
    var resolvedUrl by remember { mutableStateOf<String?>(null) }
    var resolveError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(query) {
        resolveError = null
        resolvedUrl = null
        try {
            val safe = query.trim().ifEmpty { "imdb" }
            val first = safe.first().lowercaseChar()
            val encoded = URLEncoder.encode(safe, "UTF-8")
            val suggestionUrl = "https://v2.sg.media-imdb.com/suggestion/$first/$encoded.json"
            val jsonText = withContext(Dispatchers.IO) { URL(suggestionUrl).readText() }
            val obj = JSONObject(jsonText)
            val arr = obj.optJSONArray("d")
            val id = arr?.optJSONObject(0)?.optString("id")
            resolvedUrl = if (!id.isNullOrBlank()) {
                "https://m.imdb.com/title/$id/"
            } else {
                "https://m.imdb.com/find?q=$encoded"
            }
        } catch (e: Exception) {
            resolveError = e.message
            val encoded = URLEncoder.encode(query, "UTF-8")
            resolvedUrl = "https://m.imdb.com/find?q=$encoded"
        }
    }

    WebPopupDialogContent(
        url = resolvedUrl,
        onDismiss = onDismiss,
        loadingText = stringResource(R.string.loading_imdb),
        errorText = resolveError
    )
}

@Composable
private fun WebPopupDialogContent(
    url: String?,
    onDismiss: () -> Unit,
    loadingText: String,
    errorText: String?
) {
    var isLoading by remember { mutableStateOf(true) }
    LaunchedEffect(url) {
        isLoading = true
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .fillMaxHeight(0.82f)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (url == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        androidx.compose.material3.CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(loadingText)
                        if (!errorText.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(errorText, color = MaterialTheme.colorScheme.error)
                        }
                    }
                } else {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.userAgentString = settings.userAgentString + " Mobile"
                                settings.setSupportZoom(false)
                                settings.builtInZoomControls = false
                                settings.displayZoomControls = false
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(
                                        view: WebView?,
                                        url: String?,
                                        favicon: android.graphics.Bitmap?
                                    ) {
                                        isLoading = true
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        isLoading = false
                                    }
                                }
                                loadUrl(url)
                            }
                        },
                        update = { view ->
                            if (view.url != url) {
                                isLoading = true
                                view.loadUrl(url)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            androidx.compose.material3.CircularProgressIndicator()
                            Spacer(Modifier.height(12.dp))
                            Text(loadingText)
                        }
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_close))
                }
            }
        }
    }
}
