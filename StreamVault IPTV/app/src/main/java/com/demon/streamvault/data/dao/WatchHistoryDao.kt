package com.demon.streamvault.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.WatchHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchHistoryDao {
    @Query(
        "SELECT * FROM watch_history " +
            "WHERE serviceId = :serviceId AND type = :type " +
            "ORDER BY updatedAt DESC"
    )
    fun getHistoryByType(serviceId: Long, type: ContentType): Flow<List<WatchHistoryEntity>>

    @Query(
        "SELECT mediaItemId FROM watch_history " +
            "WHERE serviceId = :serviceId AND type = :type " +
            "ORDER BY updatedAt DESC"
    )
    suspend fun getHistoryIdsByTypeOrdered(serviceId: Long, type: ContentType): List<Long>

    @Query("SELECT COUNT(*) FROM watch_history WHERE serviceId = :serviceId")
    suspend fun countAll(serviceId: Long): Int

    @Query("SELECT COUNT(*) FROM watch_history WHERE serviceId = :serviceId AND type = :type")
    suspend fun countByType(serviceId: Long, type: ContentType): Int

    @Query(
        "SELECT * FROM watch_history " +
            "WHERE serviceId = :serviceId AND lastPosition > 0 " +
            "ORDER BY updatedAt DESC LIMIT :limit"
    )
    fun getContinueWatching(serviceId: Long, limit: Int = 20): Flow<List<WatchHistoryEntity>>

    @Query(
        "SELECT * FROM watch_history " +
            "WHERE serviceId = :serviceId AND type = :type AND mediaItemId = :mediaItemId " +
            "LIMIT 1"
    )
    suspend fun getHistory(serviceId: Long, type: ContentType, mediaItemId: Long): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(history: WatchHistoryEntity): Long

    @Update
    suspend fun updateHistory(history: WatchHistoryEntity)

    @Query(
        "UPDATE watch_history " +
            "SET lastPosition = :position, updatedAt = :timestamp " +
            "WHERE serviceId = :serviceId AND type = :type AND mediaItemId = :mediaItemId"
    )
    suspend fun updateWatchProgress(
        serviceId: Long,
        type: ContentType,
        mediaItemId: Long,
        position: Long,
        timestamp: Long
    )

    @Query("DELETE FROM watch_history WHERE serviceId = :serviceId AND type = :type")
    suspend fun deleteHistoryByType(serviceId: Long, type: ContentType)

    @Query(
        "DELETE FROM watch_history " +
            "WHERE serviceId = :serviceId AND type = :type AND mediaItemId = :mediaItemId"
    )
    suspend fun deleteHistoryItem(serviceId: Long, type: ContentType, mediaItemId: Long)

    @Query(
        "DELETE FROM watch_history " +
            "WHERE serviceId = :serviceId AND type = 'EPISODE' AND parentItemId = :seriesItemId"
    )
    suspend fun deleteEpisodeHistoryForSeries(serviceId: Long, seriesItemId: Long)

    @Query("DELETE FROM watch_history WHERE serviceId = :serviceId")
    suspend fun deleteAllHistory(serviceId: Long)
}
