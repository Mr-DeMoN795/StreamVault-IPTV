package com.demon.streamvault.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "favorites",
    indices = [Index(value = ["serviceId", "mediaItemId"], unique = true)]
)
data class FavoriteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val serviceId: Long,
    val mediaItemId: Long,
    val type: ContentType,
    val addedAt: Long = System.currentTimeMillis()
)
