package com.demon.streamvault.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.demon.streamvault.data.model.StreamSource
import kotlinx.coroutines.flow.Flow

@Dao
interface StreamSourceDao {
    @Query("SELECT * FROM stream_sources WHERE mediaItemId = :mediaItemId ORDER BY id ASC")
    fun observeSources(mediaItemId: Long): Flow<List<StreamSource>>

    @Query("SELECT * FROM stream_sources WHERE mediaItemId = :mediaItemId ORDER BY id ASC")
    suspend fun getSources(mediaItemId: Long): List<StreamSource>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sources: List<StreamSource>)

    @Query("DELETE FROM stream_sources WHERE mediaItemId = :mediaItemId")
    suspend fun deleteByMediaItem(mediaItemId: Long)

    @Query("DELETE FROM stream_sources WHERE mediaItemId IN (SELECT uid FROM media_items WHERE serviceId = :serviceId)")
    suspend fun deleteByService(serviceId: Long)
}
