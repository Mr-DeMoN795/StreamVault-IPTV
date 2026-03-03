package com.demon.streamvault.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "epg_programs",
    indices = [
        Index(value = ["serviceId"]),
        Index(value = ["channelMediaItemId", "start"])
    ]
)
data class EpgProgram(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val serviceId: Long,
    val channelMediaItemId: Long,
    val start: Long,
    val end: Long,
    val title: String,
    val description: String? = null
)
