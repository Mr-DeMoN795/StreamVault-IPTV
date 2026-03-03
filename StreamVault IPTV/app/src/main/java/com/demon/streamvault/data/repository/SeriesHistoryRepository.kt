package com.demon.streamvault.data.repository

import com.demon.streamvault.data.dao.MediaItemDao
import com.demon.streamvault.data.dao.SeriesContinueWatchingDao
import com.demon.streamvault.data.model.MediaItemEntity
import com.demon.streamvault.data.model.SeriesContinueWatchingEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SeriesHistoryRepository @Inject constructor(
    private val seriesContinueWatchingDao: SeriesContinueWatchingDao,
    private val mediaItemDao: MediaItemDao
) {
    suspend fun updateProgress(
        serviceId: Long,
        seriesId: Long,
        episodeId: Long,
        pos: Long,
        dur: Long,
        meta: SeriesProgressMeta?
    ) {
        val now = System.currentTimeMillis()
        val entity = SeriesContinueWatchingEntity(
            id = 0L,
            serviceId = serviceId,
            seriesId = seriesId,
            currentEpisodeId = episodeId,
            positionMs = pos.coerceAtLeast(0L),
            durationMs = dur.coerceAtLeast(0L),
            updatedAt = now,
            seasonNumber = meta?.seasonNumber,
            episodeNumber = meta?.episodeNumber,
            episodeTitle = meta?.episodeTitle,
            seriesTitle = meta?.seriesTitle,
            posterUrl = meta?.posterUrl
        )
        seriesContinueWatchingDao.upsert(entity)
        mediaItemDao.updatePlaybackPositionOnly(episodeId, pos.coerceAtLeast(0L))
    }

    suspend fun resolvePlaybackTarget(serviceId: Long, seriesId: Long): PlaybackTarget? {
        val row = seriesContinueWatchingDao.get(serviceId, seriesId) ?: return null
        mediaItemDao.getByUid(row.currentEpisodeId) ?: return null
        val remaining = row.durationMs - row.positionMs
        val shouldAdvance = row.durationMs > 0L && remaining <= FIVE_MIN_MS

        if (!shouldAdvance) {
            return PlaybackTarget(episodeId = row.currentEpisodeId, startPositionMs = row.positionMs.coerceAtLeast(0L))
        }

        val nextEpisode = mediaItemDao.getNextEpisodeInSeries(row.currentEpisodeId)
        if (nextEpisode == null) {
            return PlaybackTarget(episodeId = row.currentEpisodeId, startPositionMs = row.positionMs.coerceAtLeast(0L))
        }

        seriesContinueWatchingDao.upsert(
            row.copy(
                id = 0L,
                currentEpisodeId = nextEpisode.uid,
                positionMs = 0L,
                durationMs = parseDurationMs(nextEpisode.duration),
                updatedAt = System.currentTimeMillis(),
                seasonNumber = nextEpisode.season,
                episodeNumber = nextEpisode.episodeNum,
                episodeTitle = nextEpisode.title,
                seriesTitle = row.seriesTitle,
                posterUrl = row.posterUrl
            )
        )
        mediaItemDao.updatePlaybackPositionOnly(nextEpisode.uid, 0L)
        return PlaybackTarget(episodeId = nextEpisode.uid, startPositionMs = 0L)
    }

    fun observeByService(serviceId: Long): Flow<List<SeriesContinueWatchingItem>> {
        return seriesContinueWatchingDao.observeByService(serviceId)
            .map { rows -> rows.map { it.toUi() } }
    }

    suspend fun delete(serviceId: Long, seriesId: Long) {
        seriesContinueWatchingDao.delete(serviceId, seriesId)
    }

    private fun SeriesContinueWatchingEntity.toUi(): SeriesContinueWatchingItem {
        val remaining = if (durationMs > 0L) (durationMs - positionMs).coerceAtLeast(0L) else 0L
        return SeriesContinueWatchingItem(
            serviceId = serviceId,
            seriesId = seriesId,
            currentEpisodeId = currentEpisodeId,
            positionMs = positionMs,
            durationMs = durationMs,
            updatedAt = updatedAt,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            episodeTitle = episodeTitle,
            seriesTitle = seriesTitle,
            posterUrl = posterUrl,
            remainingMs = remaining
        )
    }

    private fun parseDurationMs(raw: String?): Long {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return 0L
        val parts = value.split(":")
        val seconds = when (parts.size) {
            3 -> {
                val h = parts[0].toLongOrNull() ?: return 0L
                val m = parts[1].toLongOrNull() ?: return 0L
                val s = parts[2].toLongOrNull() ?: return 0L
                h * 3600L + m * 60L + s
            }
            2 -> {
                val m = parts[0].toLongOrNull() ?: return 0L
                val s = parts[1].toLongOrNull() ?: return 0L
                m * 60L + s
            }
            1 -> parts[0].toLongOrNull() ?: return 0L
            else -> return 0L
        }
        return seconds * 1000L
    }

    companion object {
        private const val FIVE_MIN_MS = 5 * 60 * 1000L
    }
}

data class SeriesProgressMeta(
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val episodeTitle: String?,
    val seriesTitle: String?,
    val posterUrl: String?
)

data class PlaybackTarget(
    val episodeId: Long,
    val startPositionMs: Long
)

data class SeriesContinueWatchingItem(
    val serviceId: Long,
    val seriesId: Long,
    val currentEpisodeId: Long,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val episodeTitle: String?,
    val seriesTitle: String?,
    val posterUrl: String?,
    val remainingMs: Long
)
