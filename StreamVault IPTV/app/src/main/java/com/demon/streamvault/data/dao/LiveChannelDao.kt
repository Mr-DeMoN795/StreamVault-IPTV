package com.demon.streamvault.data.dao

import androidx.room.*
import com.demon.streamvault.data.model.LiveChannel
import kotlinx.coroutines.flow.Flow

@Dao
interface LiveChannelDao {
    @Query("SELECT * FROM live_channels ORDER BY name ASC")
    fun getAllChannels(): Flow<List<LiveChannel>>

    @Query("SELECT * FROM live_channels WHERE categoryId = :categoryId ORDER BY name ASC")
    fun getChannelsByCategory(categoryId: String): Flow<List<LiveChannel>>

    @Query("SELECT * FROM live_channels WHERE streamId = :streamId LIMIT 1")
    suspend fun getChannelById(streamId: String): LiveChannel?
    
    @Query("SELECT * FROM live_channels WHERE streamId = :streamId LIMIT 1")
    fun observeChannelById(streamId: String): Flow<LiveChannel?>

    @Query("SELECT * FROM live_channels ORDER BY added DESC LIMIT :limit")
    fun getLatestChannels(limit: Int = 20): Flow<List<LiveChannel>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannel(channel: LiveChannel): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<LiveChannel>)

    @Update
    suspend fun updateChannel(channel: LiveChannel)

    @Query("UPDATE live_channels SET isFavorite = :isFavorite WHERE streamId = :streamId")
    suspend fun updateFavorite(streamId: String, isFavorite: Boolean)

    @Query("UPDATE live_channels SET lastWatchedAt = :timestamp, playbackPosition = :position WHERE streamId = :streamId")
    suspend fun updateWatchProgress(streamId: String, timestamp: Long, position: Long)

    @Query("SELECT * FROM live_channels WHERE streamId IN (:ids)")
    suspend fun getChannelsByIds(ids: List<String>): List<LiveChannel>

    @Query("SELECT COUNT(*) FROM live_channels")
    suspend fun count(): Int

    @Query("SELECT streamId, isFavorite, lastWatchedAt, playbackPosition FROM live_channels WHERE streamId IN (:ids)")
    suspend fun getSyncStates(ids: List<String>): List<LiveChannelSyncState>

    @Query("DELETE FROM live_channels")
    suspend fun deleteAll()
}

data class LiveChannelSyncState(
    val streamId: String,
    val isFavorite: Boolean,
    val lastWatchedAt: Long?,
    val playbackPosition: Long
)
