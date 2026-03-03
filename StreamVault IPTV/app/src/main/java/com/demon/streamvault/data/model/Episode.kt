package com.demon.streamvault.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "episodes",
    foreignKeys = [
        ForeignKey(
            entity = Series::class,
            parentColumns = ["seriesId"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["seriesId"]), Index(value = ["episodeId"], unique = true)]
)
data class Episode(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val episodeId: String,
    val seriesId: String,
    val title: String,
    val season: Int,
    val episodeNum: Int,
    val containerExtension: String,
    val streamUrl: String,
    val plot: String?,
    val duration: String?,
    val added: Long? = null,
    val isFavorite: Boolean = false,
    val lastWatchedAt: Long? = null,
    val playbackPosition: Long = 0L
)
