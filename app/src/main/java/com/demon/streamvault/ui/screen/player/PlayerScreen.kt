@file:OptIn(ExperimentalMaterial3Api::class, androidx.media3.common.util.UnstableApi::class)

package com.demon.streamvault.ui.screen.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.util.Log
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.MediaItemEntity
import com.demon.streamvault.data.model.StreamSource
import com.demon.streamvault.player.PlayableSource
import com.demon.streamvault.player.PlayerController
import com.demon.streamvault.player.PlayerState
import com.demon.streamvault.ui.components.Media3PlayerView
import com.demon.streamvault.ui.components.PlayerViewMode
import com.demon.streamvault.data.repository.SeriesProgressMeta
import com.demon.streamvault.data.util.LocaleSanitizer
import com.demon.streamvault.ui.viewmodel.IptvViewModel
import com.demon.streamvault.ui.viewmodel.PlayerViewModel
import org.json.JSONObject
import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.ui.TrackSelectionDialogBuilder
import androidx.media3.ui.PlayerView
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Surface
import androidx.compose.material.icons.rounded.ChevronRight
import android.media.AudioManager
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Slider
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.media3.ui.R as Media3R
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.demon.streamvault.R
import java.util.Locale

@Composable
fun PlayerScreen(
    itemId: Long,
    origin: com.demon.streamvault.ui.navigation.Origin,
    startPositionMs: Long? = null,
    onBack: () -> Unit,
    onNavigateToPlayer: (Long, Long?) -> Unit,
    viewModel: IptvViewModel = hiltViewModel(),
    playerViewModel: PlayerViewModel = hiltViewModel(),
    controller: PlayerController = androidx.hilt.navigation.compose.hiltViewModel<PlayerControllerViewModel>().controller
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val window = (context as? Activity)?.window

    var currentPlaybackId by remember(itemId) { mutableStateOf(itemId) }
    var currentStartPositionMs by remember(itemId) { mutableStateOf(startPositionMs) }
    var episodeLoadNonce by remember(itemId) { mutableStateOf(0) }
    var episodeSwitchLoading by remember(itemId) { mutableStateOf(false) }
    var episodeSwitchError by remember(itemId) { mutableStateOf<String?>(null) }
    var pendingEpisodeSwitchOldId by remember(itemId) { mutableStateOf<Long?>(null) }
    var autoRetryCount by remember(itemId) { mutableStateOf(0) }
    var exitHandled by remember(itemId) { mutableStateOf(false) }

    val item by viewModel.observeItem(currentPlaybackId).collectAsState(initial = null)
    val parentSeriesId = item?.parentItemId
    val parentSeries by remember(parentSeriesId) {
        if (parentSeriesId != null) viewModel.observeItem(parentSeriesId)
        else flowOf(null)
    }.collectAsState(initial = null)
    val sources by viewModel.observeSources(currentPlaybackId).collectAsState(initial = emptyList())
    val state by controller.state.collectAsState()
    val error by controller.error.collectAsState()
    val liveItems by remember(item?.uid, item?.categoryId, item?.type) {
        if (item?.type == ContentType.LIVE) {
            val categoryId = item?.categoryId
            if (categoryId != null) viewModel.observeItemsByCategory(ContentType.LIVE, categoryId)
            else viewModel.observeItems(ContentType.LIVE)
        } else {
            flowOf(emptyList())
        }
    }.collectAsState(initial = emptyList())
    val episodeItems by remember(item?.uid, item?.parentItemId, item?.type) {
        val parentId = item?.parentItemId
        if (item?.type == ContentType.EPISODE && parentId != null) {
            viewModel.observeEpisodes(parentId)
        } else {
            flowOf(emptyList())
        }
    }.collectAsState(initial = emptyList())
    val sortedEpisodes = remember(episodeItems) {
        episodeItems.sortedWith(
            compareBy<MediaItemEntity>(
                { it.season ?: Int.MAX_VALUE },
                { it.episodeNum ?: Int.MAX_VALUE },
                { it.title }
            )
        )
    }
    var showSettings by remember { mutableStateOf(false) }
    var showPlayerOptions by remember { mutableStateOf(false) }
    var showSpeedOptions by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var liveSourceIndex by remember { mutableStateOf(0) }
    var lastLiveSwitchAt by remember { mutableStateOf(0L) }
    val liveSourcesExpanded = remember(currentPlaybackId, sources, item?.type) {
        if (item?.type == ContentType.LIVE) expandLiveSources(sources, currentPlaybackId) else sources
    }
    val settingsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val speedSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val playerSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Force landscape while playing.
    DisposableEffect(Unit) {
        val activity = (context as? Activity)
        val oldOrientation = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            if (oldOrientation != null) activity.requestedOrientation = oldOrientation
        }
    }

    DisposableEffect(window) {
        if (window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val controllerInsets = WindowCompat.getInsetsController(window, window.decorView)
            controllerInsets.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controllerInsets.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val controllerInsets = WindowCompat.getInsetsController(window, window.decorView)
                controllerInsets.show(WindowInsetsCompat.Type.systemBars())
                WindowCompat.setDecorFitsSystemWindows(window, true)
            }
        }
    }

    val persistProgress: () -> Unit = persist@{
        if (exitHandled) return@persist
        val current = item ?: return@persist
        val duration = controller.player.duration.takeIf { it > 0 }
            ?: parseDurationMs(current.duration)
        playerViewModel.onPlaybackStopped(
            item = current,
            positionMs = controller.player.currentPosition,
            durationMs = duration,
            seriesMeta = if (current.type == ContentType.EPISODE) {
                SeriesProgressMeta(
                    seasonNumber = current.season,
                    episodeNumber = current.episodeNum,
                    episodeTitle = current.title,
                    seriesTitle = parentSeries?.title,
                    posterUrl = parentSeries?.poster
                )
            } else {
                null
            }
        )
    }
    val stopAndRelease: () -> Unit = {
        controller.player.stop()
        controller.release()
    }
    val navigateToItem: (Long) -> Unit = { targetId ->
        persistProgress()
        stopAndRelease()
        onNavigateToPlayer(targetId, null)
    }
    fun switchToEpisode(target: MediaItemEntity) {
        val current = item ?: return
        if (current.uid == target.uid) return
        persistProgress()
        pendingEpisodeSwitchOldId = current.uid
        episodeSwitchError = null
        episodeSwitchLoading = true
        autoRetryCount = 0
        currentPlaybackId = target.uid
        currentStartPositionMs = 0L
        val durationMs = parseDurationMs(target.duration)
        playerViewModel.onEpisodeSwitched(
            item = target,
            durationMs = durationMs,
            seriesMeta = SeriesProgressMeta(
                seasonNumber = target.season,
                episodeNumber = target.episodeNum,
                episodeTitle = target.title,
                seriesTitle = parentSeries?.title,
                posterUrl = parentSeries?.poster
            )
        )
    }
    fun switchEpisodeByOffset(delta: Int) {
        val current = item ?: return
        if (sortedEpisodes.isEmpty()) {
            val series = parentSeries
            if (series != null) viewModel.refreshEpisodesForSeries(series)
            android.widget.Toast.makeText(
                context,
                context.getString(R.string.loading_episodes),
                android.widget.Toast.LENGTH_SHORT
            ).show()
            return
        }
        val index = sortedEpisodes.indexOfFirst { it.uid == current.uid }
        val target = sortedEpisodes.getOrNull(index + delta) ?: return
        switchToEpisode(target)
    }

    LaunchedEffect(currentPlaybackId, sources, item?.uid, currentStartPositionMs) {
        val current = item ?: return@LaunchedEffect
        if (current.type == ContentType.EPISODE) return@LaunchedEffect
        val activeSources = if (current.type == ContentType.LIVE) liveSourcesExpanded else sources
        if (activeSources.isEmpty()) {
            val fallbackUrl = current.primaryStreamUrl
            if (!fallbackUrl.isNullOrBlank()) {
                controller.setPlaylist(
                    listOf(
                        PlayableSource(
                            url = fallbackUrl,
                            headers = null,
                            userAgent = null
                        )
                    ),
                    current.title,
                    autoPlay = true
                )
                // Ensure VOD/episodes start immediately.
                if (current.type != ContentType.LIVE) {
                    delay(200L)
                    controller.player.playWhenReady = true
                    controller.player.play()
                    val targetStart = currentStartPositionMs ?: current.playbackPosition
                    if (targetStart > 0L) {
                        controller.player.seekTo(targetStart)
                    } else if (currentStartPositionMs != null) {
                        controller.player.seekTo(0L)
                    }
                }
            }
            return@LaunchedEffect
        }
        val selectedSource = if (current.type == ContentType.LIVE) {
            val ordered = orderLiveSources(activeSources)
            liveSourceIndex = 0
            ordered.first()
        } else {
            selectInitialSource(current.type, activeSources)
        }
        val playable = listOf(selectedSource).map { source ->
            PlayableSource(
                url = source.url,
                headers = decodeHeaders(source.headersJson),
                userAgent = source.userAgent
            )
        }
        controller.setPlaylist(playable, current.title, autoPlay = true)
        // Ensure Live starts immediately (some devices need an explicit play after prepare).
        if (current.type == ContentType.LIVE) {
            val selected = selectedSource
            delay(300L)
            controller.player.playWhenReady = true
            controller.player.play()
            delay(1200L)
            if (!controller.player.isPlaying) {
                controller.player.playWhenReady = true
                controller.player.prepare()
                controller.player.play()
            }
            delay(1500L)
            if (!controller.player.isPlaying) {
                val retryPlayable = PlayableSource(
                    url = selected.url,
                    headers = decodeHeaders(selected.headersJson),
                    userAgent = selected.userAgent
                )
                controller.setPlaylist(listOf(retryPlayable), current.title, autoPlay = true)
            }
        }
        if (current.type != ContentType.LIVE) {
            delay(200L)
            controller.player.playWhenReady = true
            controller.player.play()
        }
        if (current.type == ContentType.LIVE) {
            // keep as-is; auto-switch handled in buffering watchdog
        }
        if (current.type != ContentType.LIVE) {
            val targetStart = currentStartPositionMs ?: current.playbackPosition
            if (targetStart > 0L) {
                controller.player.seekTo(targetStart)
            } else if (currentStartPositionMs != null) {
                controller.player.seekTo(0L)
            }
        }
    }

    LaunchedEffect(currentPlaybackId, item?.uid, episodeLoadNonce) {
        val current = item
        if (current == null) {
            if (episodeSwitchLoading.not()) {
                episodeSwitchLoading = true
            }
            return@LaunchedEffect
        }
        if (current.type != ContentType.EPISODE) {
            episodeSwitchLoading = false
            return@LaunchedEffect
        }
        episodeSwitchLoading = true
        episodeSwitchError = null
        val resolved = runCatching { viewModel.resolveStreamForItem(current.uid) }
            .getOrElse {
                episodeSwitchError = it.message ?: context.getString(R.string.unable_to_resolve_stream)
                episodeSwitchLoading = false
                return@LaunchedEffect
            }
        val selected = resolved.firstOrNull()
        if (selected == null) {
            episodeSwitchError = context.getString(R.string.unable_to_resolve_stream)
            episodeSwitchLoading = false
            return@LaunchedEffect
        }
        val playable = PlayableSource(
            url = selected.url,
            headers = selected.headers,
            userAgent = selected.userAgent
        )
        controller.playSingle(playable, current.title, autoPlay = true)
        val targetStart = currentStartPositionMs ?: current.playbackPosition
        if (targetStart > 0L) {
            controller.player.seekTo(targetStart)
        } else if (currentStartPositionMs != null) {
            controller.player.seekTo(0L)
        }
        val oldId = pendingEpisodeSwitchOldId
        if (oldId != null && oldId != current.uid) {
            Log.d("Player", "SwitchEpisode $oldId->${current.uid} url=${selected.url}")
        }
        pendingEpisodeSwitchOldId = null
        episodeSwitchLoading = false
    }

    LaunchedEffect(episodeSwitchError, error, state, currentPlaybackId) {
        if (autoRetryCount >= 3) return@LaunchedEffect
        val shouldRetryEpisode = episodeSwitchError != null
        val shouldRetryPlayer = state == PlayerState.Error
        if (!shouldRetryEpisode && !shouldRetryPlayer) return@LaunchedEffect
        delay(1200L)
        autoRetryCount++
        if (shouldRetryEpisode) {
            episodeSwitchError = null
            episodeSwitchLoading = true
            episodeLoadNonce++
        } else {
            controller.retry()
        }
    }

    LaunchedEffect(currentPlaybackId, item?.type) {
        val current = item ?: return@LaunchedEffect
        if (current.type == ContentType.LIVE) return@LaunchedEffect
        val resumeTarget = currentStartPositionMs ?: current.playbackPosition
        if (resumeTarget > 0L) return@LaunchedEffect
        delay(1500L)
        if (!controller.player.isPlaying) {
            controller.player.playWhenReady = true
            controller.player.prepare()
            controller.player.play()
        }
    }

    LaunchedEffect(sources, item?.type) {
        val current = item ?: return@LaunchedEffect
        if (current.type == ContentType.LIVE) return@LaunchedEffect
        val resumeTarget = currentStartPositionMs ?: current.playbackPosition
        if (resumeTarget > 0L) return@LaunchedEffect
        if (sources.isNotEmpty()) {
            delay(400L)
            if (!controller.player.isPlaying) {
                controller.player.playWhenReady = true
                controller.player.prepare()
                controller.player.play()
            }
        }
    }

    LaunchedEffect(state, item?.type) {
        val current = item ?: return@LaunchedEffect
        if (current.type == ContentType.LIVE) return@LaunchedEffect
        if (state == PlayerState.Paused || state == PlayerState.Idle) {
            controller.player.playWhenReady = true
            controller.player.play()
        }
        if (state == PlayerState.Playing) {
            // no-op
        }
    }

    LaunchedEffect(parentSeries?.uid) {
        val current = item ?: return@LaunchedEffect
        if (current.type != ContentType.EPISODE) return@LaunchedEffect
        if (episodeItems.isNotEmpty()) return@LaunchedEffect
        val series = parentSeries ?: return@LaunchedEffect
        viewModel.refreshEpisodesForSeries(series)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    if (!exitHandled) persistProgress()
                    controller.player.pause()
                }
                Lifecycle.Event.ON_RESUME -> controller.player.play()
                Lifecycle.Event.ON_DESTROY -> controller.release()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!exitHandled) persistProgress()
        }
    }

    LaunchedEffect(item?.uid, parentSeries?.uid) {
        while (isActive) {
            delay(7_000L)
            val current = item ?: continue
            if (current.type == ContentType.LIVE || !controller.player.isPlaying) continue
            val duration = controller.player.duration.takeIf { it > 0 } ?: parseDurationMs(current.duration)
            if (current.type == ContentType.EPISODE) {
                playerViewModel.onPlaybackProgress(
                    item = current,
                    positionMs = controller.player.currentPosition,
                    durationMs = duration,
                    seriesMeta = SeriesProgressMeta(
                        seasonNumber = current.season,
                        episodeNumber = current.episodeNum,
                        episodeTitle = current.title,
                        seriesTitle = parentSeries?.title,
                        posterUrl = parentSeries?.poster
                    )
                )
            } else {
                playerViewModel.onPlaybackProgress(
                    item = current,
                    positionMs = controller.player.currentPosition,
                    durationMs = duration,
                    seriesMeta = null
                )
            }
        }
    }

    LaunchedEffect(state, item?.type, liveSourcesExpanded) {
        val current = item ?: return@LaunchedEffect
        if (current.type != ContentType.LIVE) return@LaunchedEffect
        if (liveSourcesExpanded.size < 2) return@LaunchedEffect
        if (state != PlayerState.Buffering) return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (now - lastLiveSwitchAt < 8_000L) return@LaunchedEffect
        delay(10_000L)
        if (controller.state.value != PlayerState.Buffering) return@LaunchedEffect
        val ordered = orderLiveSources(liveSourcesExpanded)
        if (ordered.size < 2) return@LaunchedEffect
        liveSourceIndex = (liveSourceIndex + 1) % ordered.size
        lastLiveSwitchAt = System.currentTimeMillis()
        val source = ordered[liveSourceIndex]
        val playable = PlayableSource(
            url = source.url,
            headers = decodeHeaders(source.headersJson),
            userAgent = source.userAgent
        )
        controller.setPlaylist(listOf(playable), current.title, autoPlay = true)
    }

    LaunchedEffect(state, error, item?.type, liveSourcesExpanded) {
        val current = item ?: return@LaunchedEffect
        if (current.type != ContentType.LIVE) return@LaunchedEffect
        if (liveSourcesExpanded.size < 2) return@LaunchedEffect
        if (state != PlayerState.Error) return@LaunchedEffect
        val ordered = orderLiveSources(liveSourcesExpanded)
        if (ordered.size < 2) return@LaunchedEffect
        liveSourceIndex = (liveSourceIndex + 1) % ordered.size
        lastLiveSwitchAt = System.currentTimeMillis()
        val source = ordered[liveSourceIndex]
        val playable = PlayableSource(
            url = source.url,
            headers = decodeHeaders(source.headersJson),
            userAgent = source.userAgent
        )
        controller.setPlaylist(listOf(playable), current.title, autoPlay = true)
    }

    LaunchedEffect(showControls) {
        if (showControls) {
            delay(25_000L)
            if (showControls) {
                playerViewRef?.hideController()
                showControls = false
            }
        }
    }

    DisposableEffect(itemId) {
        onDispose {
            if (!exitHandled) {
                persistProgress()
                stopAndRelease()
            }
        }
    }

    val handleExit: () -> Unit = exit@{
        if (exitHandled) return@exit
        persistProgress()
        exitHandled = true
        stopAndRelease()
        onBack()
    }

    BackHandler {
        handleExit()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Media3PlayerView(
            player = controller.player,
            modifier = Modifier.fillMaxSize(),
            mode = PlayerViewMode.FULL,
            isTv = false,
            controllerTimeoutMs = 25_000,
            showNextButton = false,
            showPreviousButton = false,
            showSubtitleButton = false,
            onControllerVisibilityChanged = { visible -> showControls = visible },
            onViewReady = { playerViewRef = it },
            onViewUpdated = { playerViewRef = it },
            onNextClick = {
                val current = item ?: return@Media3PlayerView
                when (current.type) {
                    ContentType.LIVE -> {
                        val index = liveItems.indexOfFirst { it.uid == current.uid }
                        val next = liveItems.getOrNull(index + 1) ?: return@Media3PlayerView
                        navigateToItem(next.uid)
                    }
                    ContentType.EPISODE -> {
                        switchEpisodeByOffset(1)
                    }
                    ContentType.MOVIE -> Unit
                    else -> Unit
                }
            },
            onPreviousClick = {
                val current = item ?: return@Media3PlayerView
                when (current.type) {
                    ContentType.LIVE -> {
                        val index = liveItems.indexOfFirst { it.uid == current.uid }
                        val prev = liveItems.getOrNull(index - 1) ?: return@Media3PlayerView
                        navigateToItem(prev.uid)
                    }
                    ContentType.EPISODE -> {
                        switchEpisodeByOffset(-1)
                    }
                    ContentType.MOVIE -> {
                        controller.player.seekTo(0)
                        controller.player.play()
                    }
                    else -> Unit
                }
            }
        )

        if (showControls) {
            val controllerHeight = 96.dp
            val controllerPadding = controllerHeight + 16.dp
            val sideSkipOffset = 150.dp
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = handleExit) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.common_back),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = item?.title ?: "",
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    modifier = Modifier.widthIn(max = 420.dp)
                )
            }

            IconButton(
                onClick = {
                    val current = item ?: return@IconButton
                    when (current.type) {
                        ContentType.LIVE -> {
                            val index = liveItems.indexOfFirst { it.uid == current.uid }
                            val prev = liveItems.getOrNull(index - 1) ?: return@IconButton
                            navigateToItem(prev.uid)
                        }
                        ContentType.EPISODE -> {
                            switchEpisodeByOffset(-1)
                        }
                        ContentType.MOVIE -> {
                            controller.player.seekTo(0)
                            controller.player.play()
                        }
                        else -> Unit
                    }
                },
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = -sideSkipOffset)
                    .size(72.dp)
            ) {
                Icon(
                    painter = painterResource(Media3R.drawable.exo_icon_previous),
                    contentDescription = stringResource(R.string.common_previous),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(40.dp)
                )
            }

            IconButton(
                onClick = {
                    val current = item ?: return@IconButton
                    when (current.type) {
                        ContentType.LIVE -> {
                            val index = liveItems.indexOfFirst { it.uid == current.uid }
                            val next = liveItems.getOrNull(index + 1) ?: return@IconButton
                            navigateToItem(next.uid)
                        }
                        ContentType.EPISODE -> {
                            switchEpisodeByOffset(1)
                        }
                        ContentType.MOVIE -> Unit
                        else -> Unit
                    }
                },
                enabled = item?.type != ContentType.MOVIE,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = sideSkipOffset)
                    .size(72.dp)
            ) {
                Icon(
                    painter = painterResource(Media3R.drawable.exo_icon_next),
                    contentDescription = stringResource(R.string.common_next),
                    tint = if (item?.type == ContentType.MOVIE)
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(40.dp)
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = controllerPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VolumeControlBar(
                    modifier = Modifier
                        .width(320.dp)
                        .padding(end = 8.dp),
                    audioManager = context.getSystemService(AudioManager::class.java)
                )
                IconButton(onClick = { showSettings = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.settings_title),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

        }

        if (episodeSwitchLoading || state == PlayerState.Buffering || state == PlayerState.Idle) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }

        val showErrorOverlay = episodeSwitchError != null || state == PlayerState.Error
        if (showErrorOverlay) {
            val errorMessage = episodeSwitchError
                ?: error?.takeIf { it.contains("coroutine scope left the composition", ignoreCase = true).not() }
                ?: stringResource(R.string.playback_error)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            sheetState = settingsSheetState
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Text(
                    text = if (item?.type == ContentType.MOVIE) stringResource(R.string.movie_settings)
                    else if (item?.type == ContentType.SERIES) stringResource(R.string.series_settings)
                    else stringResource(R.string.live_settings),
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.player_settings_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                SettingsRow(
                    title = stringResource(R.string.player),
                    subtitle = stringResource(R.string.player_subtitle),
                    onClick = {
                        showPlayerOptions = true
                        showSettings = false
                    }
                )
                SettingsRow(
                    title = stringResource(R.string.speed),
                    subtitle = stringResource(R.string.speed_subtitle),
                    onClick = {
                        showSpeedOptions = true
                        showSettings = false
                    }
                )
                SettingsRow(
                    title = stringResource(R.string.audio),
                    subtitle = stringResource(R.string.audio_subtitle),
                    onClick = {
                        TrackSelectionDialogBuilder(
                            context,
                            context.getString(R.string.audio),
                            controller.player,
                            C.TRACK_TYPE_AUDIO
                        ).build().show()
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showSpeedOptions) {
        ModalBottomSheet(
            onDismissRequest = { showSpeedOptions = false },
            sheetState = speedSheetState
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(text = stringResource(R.string.speed), style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(12.dp))
                val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                val current = controller.player.playbackParameters.speed
                speeds.forEach { value ->
                    SettingsRadioRow(
                        title = "${value}x",
                        selected = current == value,
                        onClick = {
                            controller.player.setPlaybackSpeed(value)
                            showSpeedOptions = false
                        }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showPlayerOptions) {
        ModalBottomSheet(
            onDismissRequest = { showPlayerOptions = false },
            sheetState = playerSheetState
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(text = stringResource(R.string.player), style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(12.dp))
                val options = liveSourcesExpanded.mapNotNull { source ->
                    val label = when {
                        isHlsSource(source) -> "HLS (m3u8)"
                        isTsSource(source) -> "MPEG-TS (ts)"
                        isMp4Source(source) -> "MP4"
                        else -> null
                    }
                    label?.let { it to source }
                }.distinctBy { it.first }

                if (options.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_alternate_formats),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                val currentUrl = controller.player.currentMediaItem?.localConfiguration?.uri?.toString()
                options.forEach { (label, source) ->
                    SettingsRadioRow(
                        title = label,
                        selected = currentUrl == source.url ||
                            (currentUrl == null && source == options.first().second),
                        onClick = {
                                val playable = PlayableSource(
                                    url = source.url,
                                    headers = decodeHeaders(source.headersJson),
                                    userAgent = source.userAgent
                                )
                                if (item?.type == ContentType.LIVE) {
                                    liveSourceIndex = orderLiveSources(liveSourcesExpanded)
                                        .indexOfFirst { it.url == source.url }
                                        .coerceAtLeast(0)
                                }
                                controller.setPlaylist(listOf(playable), item?.title, autoPlay = true)
                                showPlayerOptions = false
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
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

private fun selectInitialSource(type: ContentType, sources: List<StreamSource>): StreamSource {
    if (type == ContentType.LIVE) {
        return sources.firstOrNull { source ->
            source.url.contains(".m3u8", ignoreCase = true) ||
                source.format.equals("m3u8", ignoreCase = true) ||
                source.format.equals("hls", ignoreCase = true)
        } ?: sources.first()
    }
    return sources.first()
}

private fun orderLiveSources(sources: List<StreamSource>): List<StreamSource> {
    if (sources.size <= 1) return sources
    val (hls, rest) = sources.partition { src -> isHlsSource(src) }
    val (ts, other) = rest.partition { src -> isTsSource(src) }
    return (hls + ts + other).distinctBy { it.url }
}

private fun isHlsSource(source: StreamSource): Boolean {
    val fmt = source.format?.lowercase(Locale.ROOT).orEmpty()
    if (fmt.contains("m3u8") || fmt.contains("hls")) return true
    return extractExtension(source.url).equals("m3u8", ignoreCase = true) ||
        source.url.contains("m3u8", ignoreCase = true)
}

private fun isTsSource(source: StreamSource): Boolean {
    val fmt = source.format?.lowercase(Locale.ROOT).orEmpty()
    if (fmt == "ts" || fmt.contains("mpegts") || fmt.contains("mpeg-ts")) return true
    val ext = extractExtension(source.url)
    if (ext.equals("ts", ignoreCase = true)) return true
    return source.url.contains("mpegts", ignoreCase = true) ||
        source.url.contains("output=ts", ignoreCase = true) ||
        source.url.contains("type=ts", ignoreCase = true)
}

private fun isMp4Source(source: StreamSource): Boolean {
    val fmt = source.format?.lowercase(Locale.ROOT).orEmpty()
    if (fmt == "mp4") return true
    return extractExtension(source.url).equals("mp4", ignoreCase = true)
}

private fun extractExtension(url: String): String {
    val clean = url.substringBefore('#').substringBefore('?')
    val idx = clean.lastIndexOf('.')
    return if (idx >= 0 && idx < clean.length - 1) clean.substring(idx + 1) else ""
}

private fun expandLiveSources(
    sources: List<StreamSource>,
    mediaItemId: Long
): List<StreamSource> {
    if (sources.isEmpty()) return sources
    val out = ArrayList<StreamSource>()
    sources.forEach { out.add(it) }
    val firstHls = sources.firstOrNull { isHlsSource(it) }
    if (firstHls != null && sources.none { isTsSource(it) }) {
        val tsUrl = deriveTsUrl(firstHls.url)
        if (tsUrl != null && tsUrl != firstHls.url) {
            out.add(
                StreamSource(
                    mediaItemId = mediaItemId,
                    url = tsUrl,
                    headersJson = firstHls.headersJson,
                    userAgent = firstHls.userAgent,
                    drmLicenseUrl = firstHls.drmLicenseUrl,
                    format = "ts"
                )
            )
        }
    }
    return out.distinctBy { it.url }
}

private fun deriveTsUrl(url: String): String? {
    return if (url.contains(".m3u8", ignoreCase = true)) {
        url.replace(".m3u8", ".ts", ignoreCase = true)
    } else {
        null
    }
}

private fun parseDurationMs(raw: String?): Long? {
    val value = LocaleSanitizer.normalizeDigitsToAscii(raw?.trim().orEmpty())
    if (value.isEmpty()) return null
    val parts = value.split(":")
    if (parts.size >= 2) {
        val nums = parts.mapNotNull { it.toLongOrNull() }
        if (nums.size != parts.size) return null
        val seconds = when (parts.size) {
            2 -> nums[0] * 60 + nums[1]
            3 -> nums[0] * 3600 + nums[1] * 60 + nums[2]
            else -> return null
        }
        return seconds * 1000L
    }
    val digits = value.toLongOrNull() ?: return null
    // Heuristic: small numbers are likely minutes (e.g., "90")
    val seconds = if (digits <= 300L) digits * 60 else digits
    return seconds * 1000L
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clickable { onClick() },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = { Text(subtitle) },
            trailingContent = {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null
                )
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
        )
    }
}

@Composable
private fun SettingsRadioRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        leadingContent = {
            RadioButton(selected = selected, onClick = onClick)
        },
        modifier = Modifier.clickable { onClick() }
    )
}

@Composable
private fun VolumeControlBar(
    modifier: Modifier,
    audioManager: AudioManager?
) {
    if (audioManager == null) return
    val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    var volume by remember { mutableStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.VolumeDown,
            contentDescription = stringResource(R.string.volume_down),
            tint = MaterialTheme.colorScheme.onSurface
        )
        Slider(
            value = volume.toFloat(),
            onValueChange = { value ->
                volume = value.toInt()
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0)
            },
            valueRange = 0f..max.toFloat(),
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .weight(1f)
        )
        Icon(
            imageVector = Icons.Rounded.VolumeUp,
            contentDescription = stringResource(R.string.volume_up),
            tint = MaterialTheme.colorScheme.onSurface
        )
    }
}

@HiltViewModel
class PlayerControllerViewModel @Inject constructor(
    val controller: PlayerController
) : androidx.lifecycle.ViewModel()
