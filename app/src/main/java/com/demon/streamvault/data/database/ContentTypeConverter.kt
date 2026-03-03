package com.demon.streamvault.data.database

import androidx.room.TypeConverter
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.ServiceStatus
import java.util.Locale

class ContentTypeConverter {
    @TypeConverter
    fun fromContentType(value: ContentType): String = value.name

    @TypeConverter
    fun toContentType(value: String): ContentType {
        val normalized = value.uppercase(Locale.ROOT)
        return when (normalized) {
            "MOVIES" -> ContentType.MOVIE
            "SHOWS" -> ContentType.SERIES
            else -> ContentType.valueOf(normalized)
        }
    }
}

class ServiceStatusConverter {
    @TypeConverter
    fun fromStatus(value: ServiceStatus): String = value.name

    @TypeConverter
    fun toStatus(value: String): ServiceStatus = ServiceStatus.valueOf(value)
}
