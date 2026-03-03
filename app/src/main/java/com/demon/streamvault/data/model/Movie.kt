package com.demon.streamvault.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "movies",
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["name"]),
        Index(value = ["streamId"], unique = true),
        Index(value = ["added"])
    ]
)
data class Movie(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val streamId: String,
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
    val duration: String?,
    val streamUrl: String,
    val added: Long,
    val isFavorite: Boolean = false,
    val lastWatchedAt: Long? = null,
    val playbackPosition: Long = 0L
)
