package com.demon.streamvault.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "categories",
    indices = [
        Index(value = ["serviceId", "type"]),
        Index(value = ["serviceId", "name"]),
        Index(value = ["externalId"])
    ]
)
data class Category(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val serviceId: Long,
    val type: ContentType,
    val name: String,
    val order: Int = 0,
    val externalId: String? = null
)
