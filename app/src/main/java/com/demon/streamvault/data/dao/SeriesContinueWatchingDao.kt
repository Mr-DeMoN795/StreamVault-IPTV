package com.demon.streamvault.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.demon.streamvault.data.model.SeriesContinueWatchingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SeriesContinueWatchingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(progress: SeriesContinueWatchingEntity)

    @Query(
        "SELECT * FROM series_continue_watching " +
            "WHERE serviceId = :serviceId AND seriesId = :seriesId " +
            "LIMIT 1"
    )
    suspend fun get(serviceId: Long, seriesId: Long): SeriesContinueWatchingEntity?

    @Query(
        "SELECT * FROM series_continue_watching " +
            "WHERE serviceId = :serviceId " +
            "ORDER BY updatedAt DESC"
    )
    fun observeByService(serviceId: Long): Flow<List<SeriesContinueWatchingEntity>>

    @Query(
        "DELETE FROM series_continue_watching " +
            "WHERE serviceId = :serviceId AND seriesId = :seriesId"
    )
    suspend fun delete(serviceId: Long, seriesId: Long)
}
