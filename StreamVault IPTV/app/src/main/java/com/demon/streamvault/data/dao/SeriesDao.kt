package com.demon.streamvault.data.dao

import androidx.room.*
import com.demon.streamvault.data.model.Series
import kotlinx.coroutines.flow.Flow

@Dao
interface SeriesDao {
    @Query("SELECT * FROM series ORDER BY name ASC")
    fun getAllSeries(): Flow<List<Series>>

    @Query("SELECT * FROM series WHERE categoryId = :categoryId ORDER BY name ASC")
    fun getSeriesByCategory(categoryId: String): Flow<List<Series>>

    @Query("SELECT * FROM series WHERE seriesId = :seriesId LIMIT 1")
    suspend fun getSeriesById(seriesId: String): Series?
    
    @Query("SELECT * FROM series WHERE seriesId = :seriesId LIMIT 1")
    fun observeSeriesById(seriesId: String): Flow<Series?>

    // "added" is often a unix timestamp provided by Xtream.
    // Some providers send added=0 for many items; seriesId is typically numeric, so we use it as a tie-breaker.
    @Query("SELECT * FROM series ORDER BY added DESC, CAST(seriesId AS INTEGER) DESC LIMIT :limit")
    fun getLatestSeries(limit: Int = 20): Flow<List<Series>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSeries(series: Series): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSeriesList(seriesList: List<Series>)

    @Update
    suspend fun updateSeries(series: Series)

    @Query("UPDATE series SET isFavorite = :isFavorite WHERE seriesId = :seriesId")
    suspend fun updateFavorite(seriesId: String, isFavorite: Boolean)

    @Query("UPDATE series SET lastWatchedAt = :timestamp WHERE seriesId = :seriesId")
    suspend fun updateLastWatched(seriesId: String, timestamp: Long)

    @Query("SELECT * FROM series WHERE seriesId IN (:ids)")
    suspend fun getSeriesByIds(ids: List<String>): List<Series>

    @Query("SELECT COUNT(*) FROM series")
    suspend fun count(): Int

    @Query("SELECT seriesId, isFavorite, lastWatchedAt FROM series WHERE seriesId IN (:ids)")
    suspend fun getSyncStates(ids: List<String>): List<SeriesSyncState>

    @Query("DELETE FROM series")
    suspend fun deleteAll()
}

data class SeriesSyncState(
    val seriesId: String,
    val isFavorite: Boolean,
    val lastWatchedAt: Long?
)
