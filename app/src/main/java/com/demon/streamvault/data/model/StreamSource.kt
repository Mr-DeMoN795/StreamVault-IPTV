package com.demon.streamvault.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "stream_sources",
    indices = [
        Index(value = ["mediaItemId"])
    ]
)
data class StreamSource(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val mediaItemId: Long,
    val url: String,
    val headersJson: String? = null,
    val userAgent: String? = null,
    val drmLicenseUrl: String? = null,
    val format: String? = null
)
