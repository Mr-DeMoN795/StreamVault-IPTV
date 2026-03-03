package com.demon.streamvault.data.dao

import androidx.room.*
import com.demon.streamvault.data.model.Episode
import kotlinx.coroutines.flow.Flow

@Dao
interface EpisodeDao {
    @Query("SELECT * FROM episodes WHERE seriesId = :seriesId ORDER BY season ASC, episodeNum ASC")
    fun getEpisodesBySeries(seriesId: String): Flow<List<Episode>>
    
    @Query("SELECT * FROM episodes")
    fun getAllEpisodes(): Flow<List<Episode>>

    @Query("SELECT * FROM episodes WHERE episodeId = :episodeId LIMIT 1")
    suspend fun getEpisodeById(episodeId: String): Episode?
    
    @Query("SELECT * FROM episodes WHERE episodeId = :episodeId LIMIT 1")
    fun observeEpisodeById(episodeId: String): Flow<Episode?>

    @Query("SELECT * FROM episodes WHERE seriesId = :seriesId AND season = :season ORDER BY episodeNum ASC")
    fun getEpisodesBySeason(seriesId: String, season: Int): Flow<List<Episode>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpisode(episode: Episode): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpisodes(episodes: List<Episode>)

    @Update
    suspend fun updateEpisode(episode: Episode)

    @Query("UPDATE episodes SET isFavorite = :isFavorite WHERE episodeId = :episodeId")
    suspend fun updateFavorite(episodeId: String, isFavorite: Boolean)

    @Query("UPDATE episodes SET lastWatchedAt = :timestamp, playbackPosition = :position WHERE episodeId = :episodeId")
    suspend fun updateWatchProgress(episodeId: String, timestamp: Long, position: Long)

    @Query("SELECT * FROM episodes WHERE episodeId IN (:ids)")
    suspend fun getEpisodesByIds(ids: List<String>): List<Episode>

    @Query("SELECT COUNT(*) FROM episodes")
    suspend fun count(): Int

    @Query("SELECT episodeId, isFavorite, lastWatchedAt, playbackPosition FROM episodes WHERE episodeId IN (:ids)")
    suspend fun getSyncStates(ids: List<String>): List<EpisodeSyncState>

    @Query("DELETE FROM episodes WHERE seriesId = :seriesId")
    suspend fun deleteEpisodesBySeries(seriesId: String)

    @Query("DELETE FROM episodes")
    suspend fun deleteAll()
}

data class EpisodeSyncState(
    val episodeId: String,
    val isFavorite: Boolean,
    val lastWatchedAt: Long?,
    val playbackPosition: Long
)
