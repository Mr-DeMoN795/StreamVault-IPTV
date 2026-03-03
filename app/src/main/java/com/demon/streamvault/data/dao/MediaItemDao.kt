package com.demon.streamvault.data.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.MediaItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaItemDao {
    @Query(
        "SELECT * FROM media_items " +
            "WHERE serviceId = :serviceId AND type = :type " +
            "ORDER BY title COLLATE NOCASE ASC"
    )
    fun observeItems(serviceId: Long, type: ContentType): Flow<List<MediaItemEntity>>

    @Query(
        "SELECT * FROM media_items " +
            "WHERE serviceId = :serviceId AND type = :type " +
            "ORDER BY COALESCE(providerAddedAt, addedAt) DESC " +
            "LIMIT :limit"
    )
    suspend fun getRecentByType(
        serviceId: Long,
        type: ContentType,
        limit: Int
    ): List<MediaItemEntity>

    @Query(
        "SELECT * FROM media_items " +
            "WHERE serviceId = :serviceId AND type = :type"
    )
    suspend fun getByServiceAndType(serviceId: Long, type: ContentType): List<MediaItemEntity>

    @Query(
        "SELECT * FROM media_items " +
            "WHERE serviceId = :serviceId AND type = :type " +
            "ORDER BY title COLLATE NOCASE ASC"
    )
    fun pagingItems(serviceId: Long, type: ContentType): PagingSource<Int, MediaItemEntity>

    @Query(
        "SELECT * FROM media_items " +
            "WHERE serviceId = :serviceId AND type = :type " +
            "ORDER BY COALESCE(providerAddedAt, addedAt) DESC " +
            "LIMIT :limit"
    )
    fun pagingRecentlyAdded(
        serviceId: Long,
        type: ContentType,
        limit: Int
    ): PagingSource<Int, MediaItemEntity>

    @Query(
        "SELECT * FROM media_items " +
            "WHERE serviceId = :serviceId AND type = :type AND categoryId = :categoryId " +
            "ORDER BY title COLLATE NOCASE ASC"
    )
    fun pagingItemsByCategory(
        serviceId: Long,
        type: ContentType,
        categoryId: Long
    ): PagingSource<Int, MediaItemEntity>

    @Query(
        "SELECT * FROM media_items " +
            "WHERE serviceId = :serviceId AND type = :type AND categoryId = :categoryId " +
            "ORDER BY title COLLATE NOCASE ASC"
    )
    fun observeItemsByCategory(serviceId: Long, type: ContentType, categoryId: Long): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE uid = :id LIMIT 1")
    suspend fun getByUid(id: Long): MediaItemEntity?

    @Query("SELECT * FROM media_items WHERE uid = :id LIMIT 1")
    fun observeByUid(id: Long): Flow<MediaItemEntity?>

    @Query(
        "SELECT * FROM media_items " +
            "WHERE serviceId = :serviceId AND providerItemId = :providerItemId " +
            "LIMIT 1"
    )
    suspend fun getByProviderId(serviceId: Long, providerItemId: String): MediaItemEntity?

    @Query(
        "SELECT * FROM media_items " +
            "WHERE serviceId = :serviceId AND providerItemId IN (:providerItemIds)"
    )
    suspend fun getByProviderIds(serviceId: Long, providerItemIds: List<String>): List<MediaItemEntity>

    @Query(
        "SELECT * FROM media_items " +
            "WHERE serviceId = :serviceId AND type = :type AND LOWER(title) LIKE '%' || LOWER(:query) || '%' " +
            "ORDER BY CASE WHEN LOWER(title) LIKE LOWER(:query) || '%' THEN 0 ELSE 1 END, " +
            "title COLLATE NOCASE ASC"
    )
    fun searchItems(serviceId: Long, type: ContentType, query: String): PagingSource<Int, MediaItemEntity>

    @Query(
        "SELECT * FROM media_items " +
            "WHERE serviceId = :serviceId AND LOWER(title) LIKE '%' || LOWER(:query) || '%' " +
            "ORDER BY CASE WHEN LOWER(title) LIKE LOWER(:query) || '%' THEN 0 ELSE 1 END, " +
            "title COLLATE NOCASE ASC"
    )
    fun searchItemsAll(serviceId: Long, query: String): PagingSource<Int, MediaItemEntity>

    @Query(
        """
        SELECT * FROM media_items
        WHERE serviceId = :serviceId
          AND type = 'LIVE'
          AND LOWER(title) LIKE '%' || LOWER(:query) || '%'
        ORDER BY CASE WHEN LOWER(title) LIKE LOWER(:query) || '%' THEN 0 ELSE 1 END,
          title COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    fun searchLive(serviceId: Long, query: String, limit: Int): Flow<List<MediaItemEntity>>

    @Query(
        """
        SELECT * FROM media_items
        WHERE serviceId = :serviceId
          AND type = 'MOVIE'
          AND LOWER(title) LIKE '%' || LOWER(:query) || '%'
        ORDER BY CASE WHEN LOWER(title) LIKE LOWER(:query) || '%' THEN 0 ELSE 1 END,
          title COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    fun searchMovies(serviceId: Long, query: String, limit: Int): Flow<List<MediaItemEntity>>

    @Query(
        """
        SELECT * FROM media_items
        WHERE serviceId = :serviceId
          AND type = 'SERIES'
          AND LOWER(title) LIKE '%' || LOWER(:query) || '%'
        ORDER BY CASE WHEN LOWER(title) LIKE LOWER(:query) || '%' THEN 0 ELSE 1 END,
          title COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    fun searchSeries(serviceId: Long, query: String, limit: Int): Flow<List<MediaItemEntity>>

    @Query(
        """
        SELECT * FROM media_items
        WHERE serviceId = :serviceId
          AND type = 'EPISODE'
          AND LOWER(title) LIKE '%' || LOWER(:query) || '%'
        ORDER BY CASE WHEN LOWER(title) LIKE LOWER(:query) || '%' THEN 0 ELSE 1 END,
          title COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    fun searchEpisodes(serviceId: Long, query: String, limit: Int): Flow<List<MediaItemEntity>>

    @Query(
        "SELECT * FROM media_items " +
            "WHERE parentItemId = :seriesItemId AND type = :type " +
            "ORDER BY season ASC, episodeNum ASC, title COLLATE NOCASE ASC"
    )
    fun observeEpisodes(seriesItemId: Long, type: ContentType = ContentType.EPISODE): Flow<List<MediaItemEntity>>

    @Query(
        """
        SELECT * FROM media_items
        WHERE parentItemId = :seriesItemId AND type = :type
          AND lastWatchedAt IS NOT NULL
        ORDER BY lastWatchedAt DESC
        LIMIT 1
        """
    )
    suspend fun getLastWatchedEpisodeForSeries(
        seriesItemId: Long,
        type: ContentType = ContentType.EPISODE
    ): MediaItemEntity?

    @Query(
        """
        SELECT * FROM media_items
        WHERE parentItemId = :seriesItemId AND type = :type
        ORDER BY season DESC, episodeNum DESC, title COLLATE NOCASE DESC
        LIMIT 1
        """
    )
    suspend fun getLatestEpisodeForSeries(
        seriesItemId: Long,
        type: ContentType = ContentType.EPISODE
    ): MediaItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MediaItemEntity>)

    @Query("DELETE FROM media_items WHERE serviceId = :serviceId AND type = :type")
    suspend fun deleteByServiceAndType(serviceId: Long, type: ContentType)

    @Query(
        """
        DELETE FROM media_items
        WHERE parentItemId = (
            SELECT uid FROM media_items
            WHERE serviceId = :serviceId
              AND providerItemId = :parentProviderItemId
              AND type = :seriesType
            LIMIT 1
        )
          AND type = :episodeType
        """
    )
    suspend fun deleteEpisodesByParentProviderId(
        serviceId: Long,
        parentProviderItemId: String,
        seriesType: ContentType,
        episodeType: ContentType
    )

    @Query("DELETE FROM media_items WHERE serviceId = :serviceId")
    suspend fun deleteByService(serviceId: Long)

    @Query("UPDATE media_items SET isFavorite = :isFavorite WHERE uid = :mediaItemId")
    suspend fun updateFavorite(mediaItemId: Long, isFavorite: Boolean)

    @Query("UPDATE media_items SET isFavorite = :isFavorite WHERE uid = :uid")
    suspend fun setFavorite(uid: Long, isFavorite: Boolean)

    @Query(
        """
        SELECT * FROM media_items
        WHERE serviceId = :serviceId
          AND isFavorite = 1
          AND type IN (:types)
        ORDER BY title COLLATE NOCASE ASC
        """
    )
    fun pagingFavorites(
        serviceId: Long,
        types: List<ContentType>
    ): PagingSource<Int, MediaItemEntity>

    @Query(
        """
        SELECT * FROM media_items
        WHERE serviceId = :serviceId
          AND isFavorite = 1
          AND type IN (:types)
        ORDER BY title COLLATE NOCASE ASC
        """
    )
    fun observeFavorites(
        serviceId: Long,
        types: List<ContentType>
    ): Flow<List<MediaItemEntity>>

    @Query(
        "UPDATE media_items SET playbackPosition = :position, lastWatchedAt = :timestamp " +
            "WHERE uid = :mediaItemId"
    )
    suspend fun updatePlayback(mediaItemId: Long, position: Long, timestamp: Long)

    @Query(
        "UPDATE media_items SET playbackPosition = :position " +
            "WHERE uid = :mediaItemId"
    )
    suspend fun updatePlaybackPositionOnly(mediaItemId: Long, position: Long)

    @Query(
        "UPDATE media_items SET lastWatchedAt = :watchedAt, playbackPosition = :positionMs " +
            "WHERE uid = :uid"
    )
    suspend fun upsertHistory(uid: Long, watchedAt: Long, positionMs: Long)

    @Query(
        "UPDATE media_items SET lastWatchedAt = NULL, playbackPosition = 0 " +
            "WHERE uid = :uid"
    )
    suspend fun removeFromHistory(uid: Long)

    @Query(
        """
        SELECT * FROM media_items
        WHERE serviceId = :serviceId
          AND lastWatchedAt IS NOT NULL
          AND type IN (:types)
        ORDER BY lastWatchedAt DESC
        """
    )
    fun pagingHistory(
        serviceId: Long,
        types: List<ContentType>
    ): PagingSource<Int, MediaItemEntity>

    @Query(
        """
        SELECT * FROM media_items
        WHERE serviceId = :serviceId
          AND lastWatchedAt IS NOT NULL
          AND type IN (:types)
        ORDER BY lastWatchedAt DESC
        """
    )
    fun observeHistory(
        serviceId: Long,
        types: List<ContentType>
    ): Flow<List<MediaItemEntity>>

    @Query(
        """
        SELECT s.*
        FROM media_items s
        WHERE s.serviceId = :serviceId
          AND s.type = :seriesType
          AND EXISTS (
              SELECT 1 FROM media_items e
              WHERE e.parentItemId = s.uid
                AND e.type = :episodeType
                AND e.lastWatchedAt IS NOT NULL
          )
        ORDER BY (
            SELECT MAX(e.lastWatchedAt) FROM media_items e
            WHERE e.parentItemId = s.uid AND e.type = :episodeType
        ) DESC
        """
    )
    fun observeSeriesHistory(
        serviceId: Long,
        seriesType: ContentType = ContentType.SERIES,
        episodeType: ContentType = ContentType.EPISODE
    ): Flow<List<MediaItemEntity>>

    @Query(
        """
        SELECT s.*
        FROM media_items s
        WHERE s.serviceId = :serviceId
          AND s.type = :seriesType
          AND EXISTS (
              SELECT 1 FROM media_items e
              WHERE e.parentItemId = s.uid
                AND e.type = :episodeType
                AND e.lastWatchedAt IS NOT NULL
          )
        ORDER BY (
            SELECT MAX(e.lastWatchedAt) FROM media_items e
            WHERE e.parentItemId = s.uid AND e.type = :episodeType
        ) DESC
        """
    )
    fun pagingSeriesHistory(
        serviceId: Long,
        seriesType: ContentType = ContentType.SERIES,
        episodeType: ContentType = ContentType.EPISODE
    ): PagingSource<Int, MediaItemEntity>

    @Query(
        "UPDATE media_items SET lastWatchedAt = NULL, playbackPosition = 0 " +
            "WHERE parentItemId = :seriesItemId AND type = :type"
    )
    suspend fun clearHistoryByParent(seriesItemId: Long, type: ContentType = ContentType.EPISODE)

    @Query(
        """
        SELECT e2.*
        FROM media_items e2
        WHERE e2.type = :episodeType
          AND e2.parentItemId = (
              SELECT parentItemId
              FROM media_items
              WHERE uid = :currentEpisodeId
              LIMIT 1
          )
          AND (
              COALESCE(e2.season, 2147483647) > COALESCE((SELECT season FROM media_items WHERE uid = :currentEpisodeId LIMIT 1), 2147483647)
              OR (
                  COALESCE(e2.season, 2147483647) = COALESCE((SELECT season FROM media_items WHERE uid = :currentEpisodeId LIMIT 1), 2147483647)
                  AND COALESCE(e2.episodeNum, 2147483647) > COALESCE((SELECT episodeNum FROM media_items WHERE uid = :currentEpisodeId LIMIT 1), 2147483647)
              )
              OR (
                  COALESCE(e2.season, 2147483647) = COALESCE((SELECT season FROM media_items WHERE uid = :currentEpisodeId LIMIT 1), 2147483647)
                  AND COALESCE(e2.episodeNum, 2147483647) = COALESCE((SELECT episodeNum FROM media_items WHERE uid = :currentEpisodeId LIMIT 1), 2147483647)
                  AND e2.uid > :currentEpisodeId
              )
          )
        ORDER BY COALESCE(e2.season, 2147483647) ASC, COALESCE(e2.episodeNum, 2147483647) ASC, e2.uid ASC
        LIMIT 1
        """
    )
    suspend fun getNextEpisodeInSeries(
        currentEpisodeId: Long,
        episodeType: ContentType = ContentType.EPISODE
    ): MediaItemEntity?

    @Query("SELECT COUNT(*) FROM media_items WHERE serviceId = :serviceId")
    suspend fun countAll(serviceId: Long): Int

    @Query("SELECT COUNT(*) FROM media_items WHERE serviceId = :serviceId AND type = :type")
    suspend fun countByType(serviceId: Long, type: ContentType): Int

    @Query("SELECT COUNT(*) FROM media_items WHERE serviceId = :serviceId AND type = :type")
    fun observeCountByType(serviceId: Long, type: ContentType): Flow<Int>

    @Query(
        """
        SELECT title, providerAddedAt, addedAt
        FROM media_items
        WHERE serviceId = :serviceId AND type = :type
        ORDER BY COALESCE(providerAddedAt, addedAt) DESC
        LIMIT :limit
        """
    )
    fun debugRecentlyAddedSamples(
        serviceId: Long,
        type: ContentType,
        limit: Int
    ): List<RecentlyAddedSample>
}

data class RecentlyAddedSample(
    val title: String,
    val providerAddedAt: Long?,
    val addedAt: Long?
)
