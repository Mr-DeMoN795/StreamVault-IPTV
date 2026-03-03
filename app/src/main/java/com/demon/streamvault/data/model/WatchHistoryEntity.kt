package com.demon.streamvault.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "watch_history",
    indices = [
        Index(value = ["serviceId", "mediaItemId"], unique = true),
        Index(value = ["updatedAt"])
    ]
)
data class WatchHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val serviceId: Long,
    val mediaItemId: Long,
    val type: ContentType,
    val parentItemId: Long? = null,
    val lastPosition: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)
