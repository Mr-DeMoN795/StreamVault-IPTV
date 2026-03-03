package com.demon.streamvault.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "media_items",
    indices = [
        Index(value = ["serviceId", "type"]),
        Index(value = ["categoryId"]),
        Index(value = ["serviceId", "type", "title"]),
        Index(value = ["serviceId", "type", "searchTitle"]),
        Index(value = ["serviceId", "providerItemId"], unique = true)
    ]
)
data class MediaItemEntity(
    @PrimaryKey(autoGenerate = true)
    val uid: Long = 0,
    val serviceId: Long,
    val providerItemId: String,
    val categoryId: Long? = null,
    val type: ContentType,
    val title: String,
    val searchTitle: String = "",
    val logo: String? = null,
    val poster: String? = null,
    val backdrop: String? = null,
    val plot: String? = null,
    val cast: String? = null,
    val director: String? = null,
    val genre: String? = null,
    val rating: String? = null,
    val releaseDate: String? = null,
    val duration: String? = null,
    val trailer: String? = null,
    val episodeRunTime: String? = null,
    val season: Int? = null,
    val episodeNum: Int? = null,
    val parentItemId: Long? = null,
    val primaryStreamUrl: String? = null,
    val primaryStreamFormat: String? = null,
    val isFavorite: Boolean = false,
    val lastWatchedAt: Long? = null,
    val playbackPosition: Long = 0L,
    val addedAt: Long? = null,
    val providerAddedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)
