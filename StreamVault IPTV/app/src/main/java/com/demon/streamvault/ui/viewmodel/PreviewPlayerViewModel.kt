package com.demon.streamvault.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

@OptIn(UnstableApi::class)
@HiltViewModel
class PreviewPlayerViewModel @Inject constructor(
    @ApplicationContext private val context: Context
) : ViewModel() {

    private var exoPlayer: ExoPlayer? = null
    private var isTvConfigured: Boolean? = null
    private var currentId: String? = null
    private var currentUrl: String? = null

    fun ensurePlayer(isTv: Boolean): ExoPlayer {
        if (exoPlayer == null || isTvConfigured != isTv) {
            exoPlayer?.release()
            exoPlayer = buildPlayer(isTv)
            isTvConfigured = isTv
            currentId = null
            currentUrl = null
        }
        return requireNotNull(exoPlayer)
    }

    fun bind(previewId: String, url: String, isTv: Boolean) {
        val player = ensurePlayer(isTv)
        if (currentId == previewId && currentUrl == url) {
            if (!player.isPlaying) {
                player.playWhenReady = true
            }
            return
        }
        currentId = previewId
        currentUrl = url
        player.setMediaItem(MediaItem.fromUri(url))
        player.volume = 0f
        player.prepare()
        player.playWhenReady = true
    }

    fun stop() {
        exoPlayer?.let { player ->
            player.playWhenReady = false
            player.stop()
            player.clearMediaItems()
        }
        currentId = null
        currentUrl = null
    }

    override fun onCleared() {
        exoPlayer?.release()
        exoPlayer = null
    }

    private fun buildPlayer(isTv: Boolean): ExoPlayer {
        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(buildUponParameters().setForceLowestBitrate(false))
        }

        val loadControl = run {
            val minBuffer = if (isTv) 8_000 else 5_000
            val maxBuffer = if (isTv) 25_000 else 18_000
            val playBuffer = 1_000
            val rebuffer = 2_000
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(minBuffer, maxBuffer, playBuffer, rebuffer)
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        }

        return ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .build()
    }
}
