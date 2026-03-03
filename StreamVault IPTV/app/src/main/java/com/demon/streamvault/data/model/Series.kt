package com.demon.streamvault.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "series",
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["name"]),
        Index(value = ["seriesId"], unique = true),
        Index(value = ["added"])
    ]
)
data class Series(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val seriesId: String,
    val name: String,
    val categoryId: String?, // Made nullable - some servers return null
    val categoryName: String?,
    val poster: String?,
    val backdrop: String?,
    val plot: String?,
    val cast: String?,
    val director: String?,
    val genre: String?,
    val rating: String?,
    val releaseDate: String?,
    val youtubeTrailer: String?,
    val episodeRunTime: String?,
    val added: Long,
    val isFavorite: Boolean = false,
    val lastWatchedAt: Long? = null
)
