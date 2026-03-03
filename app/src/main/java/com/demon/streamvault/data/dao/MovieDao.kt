package com.demon.streamvault.data.dao

import androidx.room.*
import com.demon.streamvault.data.model.Movie
import kotlinx.coroutines.flow.Flow

@Dao
interface MovieDao {
    @Query("SELECT * FROM movies ORDER BY name ASC")
    fun getAllMovies(): Flow<List<Movie>>

    @Query("SELECT * FROM movies WHERE categoryId = :categoryId ORDER BY name ASC")
    fun getMoviesByCategory(categoryId: String): Flow<List<Movie>>

    @Query("SELECT * FROM movies WHERE streamId = :streamId LIMIT 1")
    suspend fun getMovieById(streamId: String): Movie?
    
    @Query("SELECT * FROM movies WHERE streamId = :streamId LIMIT 1")
    fun observeMovieById(streamId: String): Flow<Movie?>

    // "added" is often a unix timestamp provided by Xtream.
    // Some providers send added=0 for many items; streamId is typically numeric, so we use it as a tie-breaker.
    @Query("SELECT * FROM movies ORDER BY added DESC, CAST(streamId AS INTEGER) DESC LIMIT :limit")
    fun getLatestMovies(limit: Int = 20): Flow<List<Movie>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovie(movie: Movie): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovies(movies: List<Movie>)

    @Update
    suspend fun updateMovie(movie: Movie)

    @Query(
        """
        UPDATE movies SET
            plot = :plot,
            cast = :cast,
            director = :director,
            genre = :genre,
            rating = :rating,
            releaseDate = :releaseDate,
            duration = :duration,
            poster = COALESCE(:poster, poster),
            backdrop = COALESCE(:backdrop, backdrop)
        WHERE streamId = :streamId
        """
    )
    suspend fun updateMovieInfo(
        streamId: String,
        plot: String?,
        cast: String?,
        director: String?,
        genre: String?,
        rating: String?,
        releaseDate: String?,
        duration: String?,
        poster: String?,
        backdrop: String?
    )

    @Query("UPDATE movies SET isFavorite = :isFavorite WHERE streamId = :streamId")
    suspend fun updateFavorite(streamId: String, isFavorite: Boolean)

    @Query("UPDATE movies SET lastWatchedAt = :timestamp, playbackPosition = :position WHERE streamId = :streamId")
    suspend fun updateWatchProgress(streamId: String, timestamp: Long, position: Long)

    @Query("SELECT * FROM movies WHERE streamId IN (:ids)")
    suspend fun getMoviesByIds(ids: List<String>): List<Movie>

    @Query("SELECT COUNT(*) FROM movies")
    suspend fun count(): Int

    @Query("SELECT streamId, isFavorite, lastWatchedAt, playbackPosition FROM movies WHERE streamId IN (:ids)")
    suspend fun getSyncStates(ids: List<String>): List<MovieSyncState>

    @Query("DELETE FROM movies")
    suspend fun deleteAll()
}

data class MovieSyncState(
    val streamId: String,
    val isFavorite: Boolean,
    val lastWatchedAt: Long?,
    val playbackPosition: Long
)
