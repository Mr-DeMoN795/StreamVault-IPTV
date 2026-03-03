package com.demon.streamvault.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "live_channels",
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["name"]),
        Index(value = ["streamId"], unique = true)
    ]
)
data class LiveChannel(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val streamId: String,
    val name: String,
    val categoryId: String?, // Made nullable - some servers return null
    val categoryName: String?,
    val logo: String?,
    val streamUrl: String,
    val added: Long? = null,
    val isFavorite: Boolean = false,
    val lastWatchedAt: Long? = null,
    val playbackPosition: Long = 0L
)
