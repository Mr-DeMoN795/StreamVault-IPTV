package com.demon.streamvault.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.demon.streamvault.data.dao.CategoryDao
import com.demon.streamvault.data.dao.EpgProgramDao
import com.demon.streamvault.data.dao.FavoriteDao
import com.demon.streamvault.data.dao.MediaItemDao
import com.demon.streamvault.data.dao.SeriesContinueWatchingDao
import com.demon.streamvault.data.dao.ServiceAccountDao
import com.demon.streamvault.data.dao.StreamSourceDao
import com.demon.streamvault.data.dao.WatchHistoryDao
import com.demon.streamvault.data.database.ContentTypeConverter
import com.demon.streamvault.data.database.ServiceStatusConverter
import com.demon.streamvault.data.model.Category
import com.demon.streamvault.data.model.EpgProgram
import com.demon.streamvault.data.model.FavoriteEntity
import com.demon.streamvault.data.model.MediaItemEntity
import com.demon.streamvault.data.model.SeriesContinueWatchingEntity
import com.demon.streamvault.data.model.ServiceAccount
import com.demon.streamvault.data.model.StreamSource
import com.demon.streamvault.data.model.WatchHistoryEntity

@Database(
    entities = [
        ServiceAccount::class,
        Category::class,
        MediaItemEntity::class,
        StreamSource::class,
        EpgProgram::class,
        FavoriteEntity::class,
        WatchHistoryEntity::class,
        SeriesContinueWatchingEntity::class
    ],
    version = 15,
    exportSchema = false
)
@TypeConverters(ContentTypeConverter::class, ServiceStatusConverter::class)
abstract class StreamVaultDatabase : RoomDatabase() {
    abstract fun serviceAccountDao(): ServiceAccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun mediaItemDao(): MediaItemDao
    abstract fun streamSourceDao(): StreamSourceDao
    abstract fun epgProgramDao(): EpgProgramDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun seriesContinueWatchingDao(): SeriesContinueWatchingDao
}
