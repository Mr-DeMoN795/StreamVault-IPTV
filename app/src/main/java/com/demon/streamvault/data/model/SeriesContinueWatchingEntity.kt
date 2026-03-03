package com.demon.streamvault.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "series_continue_watching",
    indices = [
        Index(value = ["serviceId", "seriesId"], unique = true),
        Index(value = ["updatedAt"])
    ]
)
data class SeriesContinueWatchingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val serviceId: Long,
    val seriesId: Long,
    val currentEpisodeId: Long,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis(),
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String? = null,
    val seriesTitle: String? = null,
    val posterUrl: String? = null
)
