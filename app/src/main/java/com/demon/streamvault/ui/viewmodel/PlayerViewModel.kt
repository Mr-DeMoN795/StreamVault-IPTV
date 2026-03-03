package com.demon.streamvault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.demon.streamvault.data.repository.MediaRepository
import com.demon.streamvault.data.repository.SeriesHistoryRepository
import com.demon.streamvault.data.repository.SeriesProgressMeta
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val repository: MediaRepository,
    private val seriesHistoryRepository: SeriesHistoryRepository
) : ViewModel() {
    private val lastProgressWriteAtMs = mutableMapOf<Long, Long>()

    fun onPlaybackProgress(
        item: com.demon.streamvault.data.model.MediaItemEntity,
        positionMs: Long,
        durationMs: Long?,
        seriesMeta: SeriesProgressMeta? = null,
        force: Boolean = false
    ) {
        val now = System.currentTimeMillis()
        if (!force) {
            val last = lastProgressWriteAtMs[item.uid] ?: 0L
            if (now - last < PROGRESS_THROTTLE_MS) return
        }
        lastProgressWriteAtMs[item.uid] = now
        viewModelScope.launch {
            repository.recordPlaybackProgress(
                item = item,
                positionMs = positionMs,
                durationMs = durationMs
            )
            val seriesId = item.parentItemId
            if (item.type == com.demon.streamvault.data.model.ContentType.EPISODE && seriesId != null) {
                seriesHistoryRepository.updateProgress(
                    serviceId = item.serviceId,
                    seriesId = seriesId,
                    episodeId = item.uid,
                    pos = positionMs,
                    dur = durationMs ?: 0L,
                    meta = seriesMeta
                )
            }
        }
    }

    fun onPlaybackStopped(
        item: com.demon.streamvault.data.model.MediaItemEntity,
        positionMs: Long,
        durationMs: Long?,
        seriesMeta: SeriesProgressMeta? = null
    ) {
        onPlaybackProgress(
            item = item,
            positionMs = positionMs,
            durationMs = durationMs,
            seriesMeta = seriesMeta,
            force = true
        )
    }

    fun onEpisodeSwitched(
        item: com.demon.streamvault.data.model.MediaItemEntity,
        durationMs: Long?,
        seriesMeta: SeriesProgressMeta? = null
    ) {
        val seriesId = item.parentItemId ?: return
        viewModelScope.launch {
            seriesHistoryRepository.updateProgress(
                serviceId = item.serviceId,
                seriesId = seriesId,
                episodeId = item.uid,
                pos = 0L,
                dur = durationMs ?: 0L,
                meta = seriesMeta
            )
        }
    }

    companion object {
        private const val PROGRESS_THROTTLE_MS = 7_000L
    }
}
