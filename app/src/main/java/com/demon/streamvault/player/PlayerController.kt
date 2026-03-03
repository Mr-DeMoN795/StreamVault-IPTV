package com.demon.streamvault.player

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(UnstableApi::class)
@Singleton
class PlayerController @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val httpFactory = DefaultHttpDataSource.Factory()
        .setAllowCrossProtocolRedirects(true)

    private val mediaSourceFactory = DefaultMediaSourceFactory(httpFactory)

    private var _player: ExoPlayer? = null
    val player: ExoPlayer
        get() {
            if (_player == null) {
                _player = buildPlayer()
            }
            return requireNotNull(_player)
        }

    private val _state = MutableStateFlow<PlayerState>(PlayerState.Idle)
    val state: StateFlow<PlayerState> = _state

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private var retryCount = 0

    init {
        _player = buildPlayer()
    }

    private fun buildPlayer(): ExoPlayer {
        val player = ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(
                DefaultLoadControl.Builder()
                    // Lower startup/rebuffer thresholds to resume faster after seeks.
                    .setBufferDurationsMs(5_000, 25_000, 500, 1_000)
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build()
            )
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .build()

        player.repeatMode = Player.REPEAT_MODE_OFF
        player.shuffleModeEnabled = false
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                _state.value = when (playbackState) {
                    Player.STATE_IDLE -> PlayerState.Idle
                    Player.STATE_BUFFERING -> PlayerState.Buffering
                    Player.STATE_READY -> if (player.playWhenReady) PlayerState.Playing else PlayerState.Paused
                    Player.STATE_ENDED -> PlayerState.Ended
                    else -> PlayerState.Idle
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                _error.value = error.message
                _state.value = PlayerState.Error
            }
        })
        return player
    }

    fun setPlaylist(sources: List<PlayableSource>, title: String?, autoPlay: Boolean = true) {
        val mediaSources = sources.map { source ->
            val headers = source.headers?.toMutableMap() ?: mutableMapOf()
            if (!source.userAgent.isNullOrBlank()) {
                headers["User-Agent"] = source.userAgent
            }
            val item = MediaItem.Builder()
                .setUri(source.url)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(title)
                        .build()
                )
                .build()

            val perItemHttpFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setDefaultRequestProperties(headers)

            DefaultMediaSourceFactory(perItemHttpFactory).createMediaSource(item)
        }
        player.setMediaSources(mediaSources, /* resetPosition = */ true)
        player.prepare()
        player.playWhenReady = autoPlay
        if (autoPlay) {
            player.play()
        }
        retryCount = 0
        _error.value = null
    }

    fun playSingle(source: PlayableSource, title: String?, autoPlay: Boolean = true) {
        val headers = source.headers?.toMutableMap() ?: mutableMapOf()
        if (!source.userAgent.isNullOrBlank()) {
            headers["User-Agent"] = source.userAgent
        }
        val item = MediaItem.Builder()
            .setUri(source.url)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .build()
            )
            .build()
        val perItemHttpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(headers)
        val mediaSource = DefaultMediaSourceFactory(perItemHttpFactory).createMediaSource(item)

        player.stop()
        player.clearMediaItems()
        player.setMediaSource(mediaSource, /* resetPosition = */ true)
        player.prepare()
        player.playWhenReady = autoPlay
        if (autoPlay) {
            player.play()
        }
        retryCount = 0
        _error.value = null
    }

    fun retry(autoPlay: Boolean = true) {
        if (retryCount >= MAX_RETRIES) return
        retryCount++
        scope.launch {
            delay(RETRY_DELAY_MS)
            player.prepare()
            player.playWhenReady = autoPlay
        }
    }

    fun release() {
        _player?.release()
        _player = null
        _state.value = PlayerState.Idle
    }

    companion object {
        private const val MAX_RETRIES = 8
        private const val RETRY_DELAY_MS = 1500L
    }
}

data class PlayableSource(
    val url: String,
    val headers: Map<String, String>? = null,
    val userAgent: String? = null
)

sealed class PlayerState {
    data object Idle : PlayerState()
    data object Buffering : PlayerState()
    data object Playing : PlayerState()
    data object Paused : PlayerState()
    data object Ended : PlayerState()
    data object Error : PlayerState()
}
