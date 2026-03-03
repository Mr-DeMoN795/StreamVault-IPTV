package com.demon.streamvault.data.repository

import android.util.Log
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.room.withTransaction
import com.demon.streamvault.data.dao.CategoryDao
import com.demon.streamvault.data.dao.EpgProgramDao
import com.demon.streamvault.data.dao.MediaItemDao
import com.demon.streamvault.data.dao.ServiceAccountDao
import com.demon.streamvault.data.dao.StreamSourceDao
import com.demon.streamvault.data.model.Category
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.EpgProgram
import com.demon.streamvault.data.model.MediaItemEntity
import com.demon.streamvault.data.model.ServiceAccount
import com.demon.streamvault.data.model.ServiceStatus
import com.demon.streamvault.data.provider.ValidatedAccount
import com.demon.streamvault.data.model.StreamSource
import com.demon.streamvault.data.provider.ProviderRegistry
import com.demon.streamvault.data.provider.ProviderItem
import com.demon.streamvault.data.provider.ProviderStreamSource
import com.demon.streamvault.data.settings.ServiceSelectionStore
import com.demon.streamvault.data.database.StreamVaultDatabase
import com.demon.streamvault.data.util.SearchNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaRepository @Inject constructor(
    private val database: StreamVaultDatabase,
    private val serviceDao: ServiceAccountDao,
    private val categoryDao: CategoryDao,
    private val mediaItemDao: MediaItemDao,
    private val streamSourceDao: StreamSourceDao,
    private val epgProgramDao: EpgProgramDao,
    private val providerRegistry: ProviderRegistry,
    private val selectionStore: ServiceSelectionStore
) {
    private companion object {
        private const val TAG_SYNC = "SYNC"
        private const val EPISODE_PREFETCH_SERIES_LIMIT = 200
    }

    fun observeServices(): Flow<List<ServiceAccount>> = serviceDao.observeAll()

    fun observeEnabledServices(): Flow<List<ServiceAccount>> = serviceDao.observeEnabled()

    fun observeSelectedService(): Flow<ServiceAccount?> =
        selectionStore.observeSelectedServiceId()
            .combine(serviceDao.observeAll()) { selectedId, all ->
                val fallback = all.firstOrNull { it.isEnabled }
                val selected = selectedId?.let { id -> all.firstOrNull { it.id == id } }
                val resolved = selected ?: fallback
                if (resolved != null && resolved.id != selectedId) {
                    selectionStore.setSelectedServiceId(resolved.id)
                }
                resolved
            }

    suspend fun getSelectedService(): ServiceAccount? {
        val id = selectionStore.getSelectedServiceId()
        return if (id != null) serviceDao.getById(id) ?: serviceDao.getFirstEnabled()
        else serviceDao.getFirstEnabled()
    }

    fun setSelectedService(id: Long?) = selectionStore.setSelectedServiceId(id)

    suspend fun getServiceById(id: Long): ServiceAccount? = serviceDao.getById(id)

    suspend fun addService(account: ServiceAccount): Long = serviceDao.insert(account)

    suspend fun updateService(account: ServiceAccount) = serviceDao.update(account)

    suspend fun deleteService(id: Long) = serviceDao.deleteById(id)

    suspend fun setServiceEnabled(id: Long, enabled: Boolean) {
        serviceDao.setEnabled(id, enabled)
        if (!enabled) {
            serviceDao.updateConnectionStatus(id, ServiceStatus.DISCONNECTED, null)
        }
    }

    suspend fun validateService(account: ServiceAccount): Result<ValidatedAccount> {
        val provider = providerRegistry.getProvider(account.providerType)
            ?: return Result.failure(IllegalArgumentException("Unknown provider type"))
        return provider.validateCredentials(account)
    }

    suspend fun connectService(id: Long): Result<ValidatedAccount> = withContext(Dispatchers.IO) {
        val account = serviceDao.getById(id) ?: return@withContext Result.failure(
            IllegalArgumentException("Service not found")
        )
        if (!account.isEnabled) {
            serviceDao.updateConnectionStatus(id, ServiceStatus.ERROR, "Service is disabled")
            return@withContext Result.failure(IllegalStateException("Service is disabled"))
        }

        serviceDao.updateConnectionStatus(id, ServiceStatus.CONNECTING, null)
        val provider = providerRegistry.getProvider(account.providerType) ?: run {
            serviceDao.updateConnectionStatus(id, ServiceStatus.ERROR, "Unknown provider")
            return@withContext Result.failure(IllegalArgumentException("Unknown provider type"))
        }

        val result = provider.validateCredentials(account)
        if (result.isSuccess) {
            serviceDao.updateConnectionStatus(id, ServiceStatus.CONNECTED, null)
        } else {
            val msg = result.exceptionOrNull()?.message ?: "Validation failed"
            serviceDao.updateConnectionStatus(id, ServiceStatus.ERROR, msg)
        }
        return@withContext result
    }

    suspend fun disconnectService(id: Long) {
        serviceDao.updateConnectionStatus(id, ServiceStatus.DISCONNECTED, null)
    }

    suspend fun markSyncError(id: Long, message: String?) {
        serviceDao.updateSyncStatus(id, null, message)
    }

    fun observeCategories(serviceId: Long, type: ContentType): Flow<List<Category>> =
        categoryDao.observeCategories(serviceId, type)

    fun observeServiceStats(serviceId: Long): Flow<ServiceStats> {
        return combine(
            categoryDao.observeCountByType(serviceId, ContentType.LIVE),
            categoryDao.observeCountByType(serviceId, ContentType.MOVIE),
            categoryDao.observeCountByType(serviceId, ContentType.SERIES),
            mediaItemDao.observeCountByType(serviceId, ContentType.LIVE),
            mediaItemDao.observeCountByType(serviceId, ContentType.MOVIE),
            mediaItemDao.observeCountByType(serviceId, ContentType.SERIES),
            mediaItemDao.observeCountByType(serviceId, ContentType.EPISODE)
        ) { values: Array<Int> ->
            ServiceStats(
                liveCategories = values[0],
                movieCategories = values[1],
                seriesCategories = values[2],
                liveItems = values[3],
                movieItems = values[4],
                seriesItems = values[5],
                episodeItems = values[6]
            )
        }
    }

    fun observeItems(serviceId: Long, type: ContentType): Flow<List<MediaItemEntity>> =
        mediaItemDao.observeItems(serviceId, type)

    fun observeItemsByCategory(serviceId: Long, type: ContentType, categoryId: Long): Flow<List<MediaItemEntity>> =
        mediaItemDao.observeItemsByCategory(serviceId, type, categoryId)

    fun observeSeriesHistory(serviceId: Long): Flow<List<MediaItemEntity>> =
        mediaItemDao.observeSeriesHistory(serviceId)

    fun getPagedItems(serviceId: Long, type: ContentType): Flow<PagingData<MediaItemEntity>> {
        return Pager(PagingConfig(pageSize = 60, prefetchDistance = 2)) {
            mediaItemDao.pagingItems(serviceId, type)
        }.flow
    }

    fun getRecentlyAddedItems(
        serviceId: Long,
        type: ContentType,
        limit: Int = 20
    ): Flow<PagingData<MediaItemEntity>> {
        return Pager(PagingConfig(pageSize = limit, prefetchDistance = 0, initialLoadSize = limit)) {
            mediaItemDao.pagingRecentlyAdded(serviceId, type, limit)
        }.flow
    }

    fun getPagedItemsByCategory(
        serviceId: Long,
        type: ContentType,
        categoryId: Long
    ): Flow<PagingData<MediaItemEntity>> {
        return Pager(PagingConfig(pageSize = 60, prefetchDistance = 2)) {
            mediaItemDao.pagingItemsByCategory(serviceId, type, categoryId)
        }.flow
    }

    fun searchItems(serviceId: Long, type: ContentType?, query: String): Flow<PagingData<MediaItemEntity>> {
        val normalized = query.trim()
        if (normalized.isBlank()) {
            return flowOf(PagingData.empty())
        }
        return Pager(PagingConfig(pageSize = 60, prefetchDistance = 2)) {
            if (type == null) mediaItemDao.searchItemsAll(serviceId, normalized)
            else mediaItemDao.searchItems(serviceId, type, normalized)
        }.flow
    }

    fun observeSearchResultsSimple(
        serviceId: Long,
        query: String,
        limit: Int
    ): Flow<SearchResults> {
        if (query.isBlank()) {
            return flowOf(SearchResults())
        }
        return combine(
            mediaItemDao.searchLive(serviceId, query, limit),
            mediaItemDao.searchMovies(serviceId, query, limit),
            mediaItemDao.searchSeries(serviceId, query, limit),
            mediaItemDao.searchEpisodes(serviceId, query, limit)
        ) { live, movies, series, episodes ->
            SearchResults(live = live, movies = movies, series = series, episodes = episodes)
        }
    }

    fun observeSearchByType(
        serviceId: Long,
        type: ContentType,
        query: String,
        limit: Int
    ): Flow<List<MediaItemEntity>> {
        if (query.isBlank()) return flowOf(emptyList())
        return when (type) {
            ContentType.LIVE -> mediaItemDao.searchLive(serviceId, query, limit)
            ContentType.MOVIE -> mediaItemDao.searchMovies(serviceId, query, limit)
            ContentType.SERIES -> mediaItemDao.searchSeries(serviceId, query, limit)
            ContentType.EPISODE -> mediaItemDao.searchEpisodes(serviceId, query, limit)
        }
    }

    fun pagingFavorites(serviceId: Long, types: List<ContentType>): Flow<PagingData<MediaItemEntity>> {
        return Pager(PagingConfig(pageSize = 60, prefetchDistance = 2)) {
            mediaItemDao.pagingFavorites(serviceId, types)
        }.flow
    }

    fun pagingHistory(serviceId: Long, types: List<ContentType>): Flow<PagingData<MediaItemEntity>> {
        return Pager(PagingConfig(pageSize = 60, prefetchDistance = 2)) {
            mediaItemDao.pagingHistory(serviceId, types)
        }.flow
    }

    fun pagingSeriesHistory(serviceId: Long): Flow<PagingData<MediaItemEntity>> {
        return Pager(PagingConfig(pageSize = 60, prefetchDistance = 2)) {
            mediaItemDao.pagingSeriesHistory(serviceId)
        }.flow
    }

    fun observeItem(mediaItemId: Long): Flow<MediaItemEntity?> =
        mediaItemDao.observeByUid(mediaItemId).flowOn(Dispatchers.IO)

    suspend fun getItem(mediaItemId: Long): MediaItemEntity? = mediaItemDao.getByUid(mediaItemId)

    suspend fun getLastWatchedEpisodeForSeries(seriesItemId: Long): MediaItemEntity? =
        mediaItemDao.getLastWatchedEpisodeForSeries(seriesItemId)

    suspend fun getLatestEpisodeForSeries(seriesItemId: Long): MediaItemEntity? =
        mediaItemDao.getLatestEpisodeForSeries(seriesItemId)

    fun observeEpisodes(seriesItemId: Long): Flow<List<MediaItemEntity>> =
        mediaItemDao.observeEpisodes(seriesItemId)

    fun observeSources(mediaItemId: Long): Flow<List<StreamSource>> =
        streamSourceDao.observeSources(mediaItemId)

    suspend fun getSources(mediaItemId: Long): List<StreamSource> = streamSourceDao.getSources(mediaItemId)

    suspend fun resolveStreamForItem(mediaItemId: Long): List<ProviderStreamSource> =
        withContext(Dispatchers.IO) {
            val item = mediaItemDao.getByUid(mediaItemId) ?: return@withContext emptyList()
            val account = serviceDao.getById(item.serviceId) ?: return@withContext emptyList()
            val provider = providerRegistry.getProvider(account.providerType) ?: return@withContext emptyList()
            val providerItem = item.toProviderItem()
            val resolved = runCatching { provider.resolveStream(account, providerItem) }
                .getOrElse { emptyList() }
            if (resolved.isNotEmpty()) return@withContext resolved
            val fallbackUrl = item.primaryStreamUrl
            if (!fallbackUrl.isNullOrBlank()) {
                listOf(
                    ProviderStreamSource(
                        url = fallbackUrl,
                        format = item.primaryStreamFormat
                    )
                )
            } else {
                emptyList()
            }
        }

    fun observeEpg(channelMediaItemId: Long): Flow<List<EpgProgram>> =
        epgProgramDao.observePrograms(channelMediaItemId)

    suspend fun getEpgPrograms(channelMediaItemId: Long): List<EpgProgram> =
        epgProgramDao.observePrograms(channelMediaItemId).first()

    suspend fun getNowNextEpg(channelMediaItemId: Long): Pair<EpgProgram?, EpgProgram?> {
        val now = System.currentTimeMillis()
        return epgProgramDao.getNow(channelMediaItemId, now) to epgProgramDao.getNext(channelMediaItemId, now)
    }

    suspend fun refreshEpgForChannel(serviceId: Long, channel: MediaItemEntity) {
        val account = serviceDao.getById(serviceId) ?: return
        val provider = providerRegistry.getProvider(account.providerType) ?: return
        val programs = provider.fetchEpg(account, listOf(channel.providerItemId))
        if (programs.isEmpty()) return
        val mapped = programs.map {
            EpgProgram(
                serviceId = serviceId,
                channelMediaItemId = channel.uid,
                start = it.start,
                end = it.end,
                title = it.title,
                description = it.description
            )
        }
        epgProgramDao.deleteByChannel(channel.uid)
        epgProgramDao.insertAll(mapped)
    }

    suspend fun refreshEpisodesForSeries(serviceId: Long, series: MediaItemEntity) {
        val account = serviceDao.getById(serviceId) ?: return
        if (!account.isEnabled || account.status != ServiceStatus.CONNECTED) return
        val provider = providerRegistry.getProvider(account.providerType) ?: return
        val episodes = provider.fetchEpisodes(account, series.providerItemId)
        if (episodes.isEmpty()) return
        database.withTransaction {
            val categoryMap = categoryDao.getCategoriesOnce(serviceId, ContentType.SERIES)
                .associateBy { it.externalId }
            val existingEpisodes = mediaItemDao.getByServiceAndType(serviceId, ContentType.EPISODE)
                .associateBy { it.providerItemId }
            upsertItemsWithSources(
                serviceId,
                episodes,
                categoryMap,
                existingEpisodes,
                parentProviderId = series.providerItemId,
                resolvedSources = emptyMap()
            )
        }
    }

    suspend fun setFavorite(serviceId: Long, mediaItemId: Long, type: ContentType, isFavorite: Boolean) {
        mediaItemDao.setFavorite(mediaItemId, isFavorite)
    }

    fun observeFavoriteItems(serviceId: Long, type: ContentType): Flow<List<MediaItemEntity>> {
        return mediaItemDao.observeFavorites(serviceId, listOf(type)).flowOn(Dispatchers.IO)
    }

    fun observeWatchHistory(serviceId: Long, type: ContentType): Flow<List<MediaItemEntity>> {
        return mediaItemDao.observeHistory(serviceId, listOf(type)).flowOn(Dispatchers.IO)
    }

    suspend fun toggleFavorite(item: MediaItemEntity) {
        mediaItemDao.setFavorite(item.uid, !item.isFavorite)
    }

    suspend fun updateWatchProgress(
        serviceId: Long,
        mediaItemId: Long,
        type: ContentType,
        position: Long,
        parentItemId: Long? = null
    ) {
        mediaItemDao.updatePlayback(mediaItemId, position, System.currentTimeMillis())
    }

    suspend fun removeFromHistory(mediaItemId: Long) {
        mediaItemDao.removeFromHistory(mediaItemId)
    }

    suspend fun removeSeriesFromHistory(serviceId: Long, seriesItemId: Long) {
        mediaItemDao.clearHistoryByParent(seriesItemId, ContentType.EPISODE)
    }

    suspend fun recordPlaybackProgress(
        item: MediaItemEntity,
        positionMs: Long,
        durationMs: Long?
    ) {
        val now = System.currentTimeMillis()
        if (item.type == ContentType.EPISODE) {
            mediaItemDao.updatePlaybackPositionOnly(item.uid, positionMs.coerceAtLeast(0L))
            return
        }
        if (durationMs == null || durationMs <= 0L) {
            mediaItemDao.upsertHistory(item.uid, now, positionMs)
            return
        }
        val remaining = durationMs - positionMs
        val removeThresholdMs = if (item.type == ContentType.EPISODE) 5 * 60 * 1000L else 15 * 60 * 1000L

        if (remaining <= removeThresholdMs) {
            mediaItemDao.removeFromHistory(item.uid)
            if (item.type == ContentType.EPISODE) {
                val seriesId = item.parentItemId
                if (seriesId != null) {
                    val latest = mediaItemDao.getLatestEpisodeForSeries(seriesId)
                    if (latest?.uid == item.uid) {
                        mediaItemDao.clearHistoryByParent(seriesId, ContentType.EPISODE)
                    }
                }
            }
        } else {
            mediaItemDao.upsertHistory(item.uid, now, positionMs)
        }
    }

    suspend fun syncAllEnabled() {
        val enabled = serviceDao.observeEnabled().first()
        enabled.forEach { syncService(it.id) }
    }

    suspend fun getSyncDiagnosticsCounts(serviceId: Long): SyncDiagnosticsCounts {
        return SyncDiagnosticsCounts(
            liveCats = categoryDao.countByType(serviceId, ContentType.LIVE),
            live = mediaItemDao.countByType(serviceId, ContentType.LIVE),
            movieCats = categoryDao.countByType(serviceId, ContentType.MOVIE),
            movies = mediaItemDao.countByType(serviceId, ContentType.MOVIE),
            seriesCats = categoryDao.countByType(serviceId, ContentType.SERIES),
            series = mediaItemDao.countByType(serviceId, ContentType.SERIES),
            episodes = mediaItemDao.countByType(serviceId, ContentType.EPISODE)
        )
    }

    private suspend fun syncServiceInternal(
        serviceId: Long,
        prefetchEpisodesIfEmpty: Boolean
    ) = withContext(Dispatchers.IO) {
        val account = serviceDao.getById(serviceId) ?: return@withContext
        if (!account.isEnabled) return@withContext
        val provider = providerRegistry.getProvider(account.providerType) ?: return@withContext

        try {
            val types = listOf(ContentType.LIVE, ContentType.MOVIE, ContentType.SERIES)
            types.forEach { type ->
                syncServiceTypeInternal(serviceId, account, provider, type)
            }

            if (prefetchEpisodesIfEmpty) {
                prefetchEpisodesIfEmpty(serviceId, account, provider)
            }

            serviceDao.updateSyncStatus(serviceId, System.currentTimeMillis(), null)
            Log.d(TAG_SYNC, "serviceId=$serviceId sync complete")
        } catch (e: Exception) {
            serviceDao.updateSyncStatus(serviceId, null, e.message)
            throw e
        }
    }

    private suspend fun syncServiceTypeInternal(
        serviceId: Long,
        account: ServiceAccount,
        provider: com.demon.streamvault.data.provider.Provider,
        type: ContentType
    ) {
        // Fetch first. Only replace after ALL calls succeed.
        val categories = provider.fetchCategories(account, type)
        val items = if (categories.isEmpty()) {
            provider.fetchItems(account, type, null)
        } else {
            categories.flatMap { c -> provider.fetchItems(account, type, c.externalId) }
        }

        val episodesBySeries = if (type == ContentType.SERIES) {
            val out = LinkedHashMap<String, List<ProviderItem>>()
            val seriesForEpisodes = items
                .sortedWith(compareByDescending<ProviderItem> {
                    it.providerAddedAt ?: it.addedAt ?: 0L
                })
                .take(2000)
            seriesForEpisodes.forEach { series ->
                out[series.providerItemId] = provider.fetchEpisodes(account, series.providerItemId)
            }
            out
        } else emptyMap()

        val resolvedSources: Map<String, List<ProviderStreamSource>> = if (type == ContentType.LIVE) {
            items.associate { item ->
                val sources = runCatching { provider.resolveStream(account, item) }.getOrElse { emptyList() }
                val fallback = if (!item.streamUrl.isNullOrBlank()) {
                    listOf(
                        ProviderStreamSource(
                            url = item.streamUrl!!,
                            headers = item.headers,
                            userAgent = item.userAgent,
                            format = item.streamFormat
                        )
                    )
                } else {
                    emptyList()
                }
                item.providerItemId to (sources.ifEmpty { fallback })
            }
        } else {
            emptyMap()
        }

        database.withTransaction {
            // Categories replace
            categoryDao.deleteByServiceAndType(serviceId, type)
            categoryDao.insertAll(
                categories.map {
                    Category(
                        serviceId = serviceId,
                        type = type,
                        name = it.name,
                        order = it.order,
                        externalId = it.externalId
                    )
                }
            )
            val categoryMap = categoryDao.getCategoriesOnce(serviceId, type)
                .associateBy { it.externalId }

            // Items replace, but preserve favorites/playback.
            val existing = mediaItemDao.getByServiceAndType(serviceId, type)
                .associateBy { it.providerItemId }
            mediaItemDao.deleteByServiceAndType(serviceId, type)
            val mapped = upsertItemsWithSources(
                serviceId,
                items,
                categoryMap,
                existing,
                resolvedSources = resolvedSources
            )

            if (type == ContentType.SERIES) {
                val existingEpisodes = mediaItemDao.getByServiceAndType(serviceId, ContentType.EPISODE)
                    .associateBy { it.providerItemId }
                mapped.take(2000).forEach { series ->
                    val episodes = episodesBySeries[series.providerItemId].orEmpty()
                    if (episodes.isNotEmpty()) {
                        mediaItemDao.deleteEpisodesByParentProviderId(
                            serviceId = serviceId,
                            parentProviderItemId = series.providerItemId,
                            seriesType = ContentType.SERIES,
                            episodeType = ContentType.EPISODE
                        )
                        upsertItemsWithSources(
                            serviceId,
                            episodes,
                            categoryMap,
                            existingEpisodes,
                            parentProviderId = series.providerItemId,
                            resolvedSources = emptyMap()
                        )
                    }
                }
            }
        }

        if (type == ContentType.SERIES) {
            runCatching {
                val samples = mediaItemDao.debugRecentlyAddedSamples(
                    serviceId = serviceId,
                    type = ContentType.SERIES,
                    limit = 5
                )
                samples.forEach {
                    Log.d(
                        "RecentlyAddedDebug",
                        "SERIES title='${it.title}' providerAddedAt=${it.providerAddedAt} addedAt=${it.addedAt}"
                    )
                }
            }
        }
    }

    suspend fun syncService(serviceId: Long) = withContext(Dispatchers.IO) {
        val account = serviceDao.getById(serviceId) ?: return@withContext
        if (!account.isEnabled) return@withContext
        if (account.status != ServiceStatus.CONNECTED) {
            serviceDao.updateSyncStatus(serviceId, null, "Service is not connected")
            return@withContext
        }
        syncServiceInternal(serviceId, prefetchEpisodesIfEmpty = false)
    }

    suspend fun syncServiceNow(serviceId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        val account = serviceDao.getById(serviceId)
            ?: return@withContext Result.failure(IllegalArgumentException("Service not found"))
        if (!account.isEnabled) {
            serviceDao.updateSyncStatus(serviceId, null, "Service is disabled")
            return@withContext Result.failure(IllegalStateException("Service is disabled"))
        }
        if (account.status != ServiceStatus.CONNECTED) {
            serviceDao.updateSyncStatus(serviceId, null, "Service is not connected")
            return@withContext Result.failure(IllegalStateException("Service is not connected"))
        }

        serviceDao.updateConnectionStatus(serviceId, ServiceStatus.CONNECTING, null)
        return@withContext try {
            syncServiceInternal(serviceId, prefetchEpisodesIfEmpty = true)
            serviceDao.updateConnectionStatus(serviceId, ServiceStatus.CONNECTED, null)
            Result.success(Unit)
        } catch (e: Exception) {
            val msg = e.message ?: "Sync failed"
            serviceDao.updateConnectionStatus(serviceId, ServiceStatus.ERROR, msg)
            Result.failure(e)
        }
    }

    suspend fun syncServiceTypeNow(serviceId: Long, type: ContentType): Result<Unit> = withContext(Dispatchers.IO) {
        val account = serviceDao.getById(serviceId)
            ?: return@withContext Result.failure(IllegalArgumentException("Service not found"))
        if (!account.isEnabled) {
            serviceDao.updateSyncStatus(serviceId, null, "Service is disabled")
            return@withContext Result.failure(IllegalStateException("Service is disabled"))
        }
        if (account.status != ServiceStatus.CONNECTED) {
            serviceDao.updateSyncStatus(serviceId, null, "Service is not connected")
            return@withContext Result.failure(IllegalStateException("Service is not connected"))
        }
        val provider = providerRegistry.getProvider(account.providerType)
            ?: return@withContext Result.failure(IllegalArgumentException("Unknown provider type"))

        return@withContext try {
            syncServiceTypeInternal(serviceId, account, provider, type)
            if (type == ContentType.SERIES) {
                prefetchEpisodesIfEmpty(serviceId, account, provider)
            }
            serviceDao.updateSyncStatus(serviceId, System.currentTimeMillis(), null)
            Result.success(Unit)
        } catch (e: Exception) {
            val msg = e.message ?: "Sync failed"
            serviceDao.updateSyncStatus(serviceId, null, msg)
            Result.failure(e)
        }
    }

    private suspend fun prefetchEpisodesIfEmpty(
        serviceId: Long,
        account: ServiceAccount,
        provider: com.demon.streamvault.data.provider.Provider
    ) {
        val existingCount = mediaItemDao.countByType(serviceId, ContentType.EPISODE)
        if (existingCount > 0) return

        val series = mediaItemDao.getRecentByType(
            serviceId = serviceId,
            type = ContentType.SERIES,
            limit = EPISODE_PREFETCH_SERIES_LIMIT
        )
        if (series.isEmpty()) return

        val categoryMap = categoryDao.getCategoriesOnce(serviceId, ContentType.SERIES)
            .associateBy { it.externalId }

        series.forEach { s ->
            val episodes = runCatching {
                provider.fetchEpisodes(account, s.providerItemId)
            }.getOrElse { emptyList() }
            if (episodes.isEmpty()) return@forEach

            database.withTransaction {
                mediaItemDao.deleteEpisodesByParentProviderId(
                    serviceId = serviceId,
                    parentProviderItemId = s.providerItemId,
                    seriesType = ContentType.SERIES,
                    episodeType = ContentType.EPISODE
                )
                upsertItemsWithSources(
                    serviceId,
                    episodes,
                    categoryMap,
                    emptyMap(),
                    parentProviderId = s.providerItemId,
                    resolvedSources = emptyMap()
                )
            }
        }
    }

    private suspend fun upsertItemsWithSources(
        serviceId: Long,
        items: List<ProviderItem>,
        categoryMap: Map<String?, Category>,
        existingMap: Map<String, MediaItemEntity>,
        parentProviderId: String? = null,
        resolvedSources: Map<String, List<ProviderStreamSource>> = emptyMap()
    ): List<ProviderItem> {
        if (items.isEmpty()) return emptyList()

        val parentRow = parentProviderId?.let { mediaItemDao.getByProviderId(serviceId, it) }
        val toInsert = items.map { item ->
            val existingRow = existingMap[item.providerItemId]
            MediaItemEntity(
                uid = existingRow?.uid ?: 0,
                serviceId = serviceId,
                providerItemId = item.providerItemId,
                categoryId = item.categoryExternalId?.let { categoryMap[it]?.id },
                type = item.type,
                title = item.title,
                searchTitle = SearchNormalizer.normalize(item.title),
                logo = item.logo,
                poster = item.poster,
                backdrop = item.backdrop,
                plot = item.plot,
                cast = item.cast,
                director = item.director,
                genre = item.genre,
                rating = item.rating,
                releaseDate = item.releaseDate,
                duration = item.duration,
                trailer = item.trailer,
                episodeRunTime = item.episodeRunTime,
                season = item.season,
                episodeNum = item.episodeNum,
                parentItemId = parentRow?.uid,
                primaryStreamUrl = item.streamUrl,
                primaryStreamFormat = item.streamFormat,
                isFavorite = existingRow?.isFavorite ?: false,
                lastWatchedAt = existingRow?.lastWatchedAt,
                playbackPosition = existingRow?.playbackPosition ?: 0L,
                addedAt = existingRow?.addedAt ?: item.addedAt,
                providerAddedAt = item.providerAddedAt ?: existingRow?.providerAddedAt,
                updatedAt = item.updatedAt
            )
        }

        mediaItemDao.upsertAll(toInsert)

        // Refresh IDs after upsert.
        val ids = items.map { it.providerItemId }
        val refreshed = chunkedProviderLookup(serviceId, ids).associateBy { it.providerItemId }
        val sources = ArrayList<StreamSource>()
        items.forEach { item ->
            val row = refreshed[item.providerItemId] ?: return@forEach
            val resolved = resolvedSources[item.providerItemId]
            val fallback = if (!item.streamUrl.isNullOrBlank()) {
                listOf(
                    ProviderStreamSource(
                        url = item.streamUrl,
                        headers = item.headers,
                        userAgent = item.userAgent,
                        format = item.streamFormat
                    )
                )
            } else {
                emptyList()
            }
            val list = (resolved?.takeIf { it.isNotEmpty() } ?: fallback).distinctBy { it.url }
            if (list.isNotEmpty()) {
                streamSourceDao.deleteByMediaItem(row.uid)
                list.forEach { stream ->
                    sources.add(
                        StreamSource(
                            mediaItemId = row.uid,
                            url = stream.url,
                            headersJson = encodeHeaders(stream.headers),
                            userAgent = stream.userAgent,
                            drmLicenseUrl = stream.drmLicenseUrl,
                            format = stream.format
                        )
                    )
                }
            }
        }
        if (sources.isNotEmpty()) {
            streamSourceDao.insertAll(sources)
        }
        return items
    }

    private suspend fun chunkedProviderLookup(serviceId: Long, ids: List<String>): List<MediaItemEntity> {
        if (ids.isEmpty()) return emptyList()
        val out = ArrayList<MediaItemEntity>()
        val chunkSize = 900
        var i = 0
        while (i < ids.size) {
            val end = kotlin.math.min(i + chunkSize, ids.size)
            out.addAll(mediaItemDao.getByProviderIds(serviceId, ids.subList(i, end)))
            i = end
        }
        return out
    }

    private fun encodeHeaders(headers: Map<String, String>?): String? {
        if (headers.isNullOrEmpty()) return null
        return JSONObject(headers).toString()
    }

    private fun MediaItemEntity.toProviderItem(): ProviderItem {
        return ProviderItem(
            providerItemId = providerItemId,
            type = type,
            title = title,
            categoryExternalId = null,
            logo = logo,
            poster = poster,
            backdrop = backdrop,
            plot = plot,
            cast = cast,
            director = director,
            genre = genre,
            rating = rating,
            releaseDate = releaseDate,
            duration = duration,
            trailer = trailer,
            episodeRunTime = episodeRunTime,
            season = season,
            episodeNum = episodeNum,
            parentProviderItemId = null,
            providerAddedAt = providerAddedAt,
            addedAt = addedAt,
            updatedAt = updatedAt,
            streamUrl = primaryStreamUrl,
            streamFormat = primaryStreamFormat
        )
    }

    data class SyncDiagnosticsCounts(
        val liveCats: Int,
        val live: Int,
        val movieCats: Int,
        val movies: Int,
        val seriesCats: Int,
        val series: Int,
        val episodes: Int
    )

    data class ServiceStats(
        val liveCategories: Int,
        val movieCategories: Int,
        val seriesCategories: Int,
        val liveItems: Int,
        val movieItems: Int,
        val seriesItems: Int,
        val episodeItems: Int
    )

}
