package com.demon.streamvault.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.FavoriteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {
    @Query(
        "SELECT * FROM favorites " +
            "WHERE serviceId = :serviceId AND type = :type " +
            "ORDER BY addedAt DESC"
    )
    fun getFavoritesByType(serviceId: Long, type: ContentType): Flow<List<FavoriteEntity>>

    @Query("SELECT mediaItemId FROM favorites WHERE serviceId = :serviceId AND type = :type")
    suspend fun getFavoriteIdsByType(serviceId: Long, type: ContentType): List<Long>

    @Query("SELECT COUNT(*) FROM favorites WHERE serviceId = :serviceId")
    suspend fun countAll(serviceId: Long): Int

    @Query("SELECT COUNT(*) FROM favorites WHERE serviceId = :serviceId AND type = :type")
    suspend fun countByType(serviceId: Long, type: ContentType): Int

    @Query("SELECT * FROM favorites WHERE serviceId = :serviceId")
    fun getAllFavorites(serviceId: Long): Flow<List<FavoriteEntity>>

    @Query(
        "SELECT * FROM favorites " +
            "WHERE serviceId = :serviceId AND type = :type AND mediaItemId = :mediaItemId " +
            "LIMIT 1"
    )
    suspend fun getFavorite(serviceId: Long, type: ContentType, mediaItemId: Long): FavoriteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: FavoriteEntity): Long

    @Delete
    suspend fun deleteFavorite(favorite: FavoriteEntity)

    @Query(
        "DELETE FROM favorites " +
            "WHERE serviceId = :serviceId AND type = :type AND mediaItemId = :mediaItemId"
    )
    suspend fun deleteFavorite(serviceId: Long, type: ContentType, mediaItemId: Long)

    @Query("DELETE FROM favorites WHERE serviceId = :serviceId AND type = :type")
    suspend fun deleteFavoritesByType(serviceId: Long, type: ContentType)
}
