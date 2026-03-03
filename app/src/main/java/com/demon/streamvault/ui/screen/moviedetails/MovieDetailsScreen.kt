package com.demon.streamvault.ui.screen.moviedetails

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import android.os.Build
import android.Manifest
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.demon.streamvault.data.model.MediaItemEntity
import com.demon.streamvault.data.model.ServiceStatus
import com.demon.streamvault.ui.navigation.Origin
import com.demon.streamvault.ui.navigation.handleBack
import com.demon.streamvault.ui.viewmodel.IptvViewModel
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject
import com.demon.streamvault.ui.util.PerfFlags

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieDetailsScreen(
    mediaItemId: Long,
    navController: NavController,
    origin: Origin = Origin.HOME,
    viewModel: IptvViewModel = hiltViewModel()
) {
    // Observe movie via Flow to get real-time updates (including favorite state)
    val movie by viewModel.observeItem(mediaItemId).collectAsState(initial = null)
    val isDownloadUnlocked by viewModel.downloadUnlocked.collectAsState(initial = false)
    val selectedService by viewModel.selectedService.collectAsState(initial = null)
    val ctx = LocalContext.current
    var backHandled by rememberSaveable { mutableStateOf(false) }
    var pendingDownload by remember { mutableStateOf<MediaItemEntity?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingDownload?.let {
                val max = viewModel.getMaxConcurrentDownloads()
                val running = viewModel.getRunningDownloadCount()
                if (max > 0 && running >= max) {
                    Toast.makeText(ctx, "Added to queue", Toast.LENGTH_SHORT).show()
                } else if (running >= 3) {
                    Toast.makeText(ctx, "Many downloads will reduce speed", Toast.LENGTH_SHORT).show()
                }
                val ok = viewModel.enqueueMovieDownload(it)
                val msg = if (ok) "Download started" else "Download failed"
                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(ctx, "Storage permission denied", Toast.LENGTH_SHORT).show()
        }
        pendingDownload = null
    }

    // Save "opened" into History even if user never presses Play.
    LaunchedEffect(mediaItemId) { }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Movie Details") },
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
        if (movie != null) {
            val currentMovie = movie!!
            val isFav = currentMovie.isFavorite
            val canPlay = selectedService?.isEnabled == true && selectedService?.status == ServiceStatus.CONNECTED
            var showTrailer by remember { mutableStateOf(false) }
            var showImdb by remember { mutableStateOf(false) }
            val trailerUrl = "https://www.youtube.com/results?search_query=" +
                java.net.URLEncoder.encode("${currentMovie.title} trailer", "UTF-8")
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Restyled header/info (no separate Info/Trailer pages)
                item {
                    val ctx = LocalContext.current
                    val isLowSpec = remember(ctx) { PerfFlags.isLowSpecDevice(ctx) }
                    val density = LocalDensity.current
                    val posterW = remember(density) { with(density) { 120.dp.roundToPx() } }
                    val posterH = remember(density) { with(density) { 170.dp.roundToPx() } }
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            // Poster (left)
                            Surface(
                                modifier = Modifier.size(width = 120.dp, height = 170.dp),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                if (!currentMovie.poster.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(ctx)
                                            .data(currentMovie.poster)
                                            .size(posterW, posterH)
                                            .crossfade(!isLowSpec)
                                            .allowRgb565(isLowSpec)
                                            .error(android.R.drawable.ic_menu_report_image)
                                            .placeholder(android.R.drawable.ic_menu_gallery)
                                            .build(),
                                        contentDescription = currentMovie.title,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            }

                            // Info + buttons (right)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(text = currentMovie.title, style = MaterialTheme.typography.headlineSmall, maxLines = 2)

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    currentMovie.rating?.takeIf { it.isNotBlank() }?.let {
                                        InfoPill("Rating: $it")
                                    }
                                    currentMovie.duration?.takeIf { it.isNotBlank() }?.let {
                                        InfoPill(it)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { showImdb = true },
                                        modifier = Modifier.height(42.dp)
                                    ) { Text("IMDB") }
                                    Button(
                                        onClick = { showTrailer = true },
                                        modifier = Modifier.height(42.dp)
                                    ) {
                                        Icon(Icons.Rounded.OndemandVideo, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Trailer")
                                    }
                                }
                            }
                        }

                        // Play bar + favorite (like screenshot)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = {
                                    val start = currentMovie.playbackPosition.takeIf { it > 0L }
                                    val route = if (start != null) {
                                        "player/${currentMovie.uid}?origin=${origin.name}&startPositionMs=$start"
                                    } else {
                                        "player/${currentMovie.uid}?origin=${origin.name}"
                                    }
                                    navController.navigate(route)
                                },
                                modifier = Modifier.weight(1f),
                                enabled = canPlay
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Play")
                            }

                            if (isDownloadUnlocked) {
                                OutlinedButton(
                                    onClick = {
                                        val needsPermission = Build.VERSION.SDK_INT <= 28 &&
                                            ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                                        if (needsPermission) {
                                            pendingDownload = currentMovie
                                            permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                        } else {
                                            val max = viewModel.getMaxConcurrentDownloads()
                                            val running = viewModel.getRunningDownloadCount()
                                            if (max > 0 && running >= max) {
                                                Toast.makeText(ctx, "Added to queue", Toast.LENGTH_SHORT).show()
                                            } else if (running >= 3) {
                                                Toast.makeText(ctx, "Many downloads will reduce speed", Toast.LENGTH_SHORT).show()
                                            }
                                            val ok = viewModel.enqueueMovieDownload(currentMovie)
                                            val msg = if (ok) "Download started" else "Download failed"
                                            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Download")
                                }
                            }

                            IconButton(
                                onClick = {
                                viewModel.toggleFavorite(currentMovie)
                            }
                        ) {
                            Icon(
                                if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                    tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Plot (no cast/characters section)
                        if (!currentMovie.plot.isNullOrBlank()) {
                            Text(text = currentMovie.plot, style = MaterialTheme.typography.bodyMedium)
                        }

                        if (!canPlay) {
                            Text(
                                text = "Connect your IPTV service to play.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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
                    query = currentMovie.title,
                    onDismiss = { showImdb = false }
                )
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("Movie not found")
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
        loadingText = "Loading...",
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
        loadingText = "Loading IMDB...",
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
            shape = RoundedCornerShape(16.dp),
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
                        CircularProgressIndicator()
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
                            CircularProgressIndicator()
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
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }
        }
    }
}


