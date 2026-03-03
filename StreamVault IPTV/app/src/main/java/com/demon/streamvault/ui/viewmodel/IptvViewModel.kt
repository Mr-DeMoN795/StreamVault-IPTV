package com.demon.streamvault.ui.viewmodel

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import com.demon.streamvault.data.billing.BillingManager
import com.demon.streamvault.data.api.UrlNormalizer
import com.demon.streamvault.data.download.DownloadItem
import com.demon.streamvault.data.download.DownloadRepository
import com.demon.streamvault.data.model.Category
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.MediaItemEntity
import com.demon.streamvault.data.model.ServiceAccount
import com.demon.streamvault.data.model.ServiceStatus
import com.demon.streamvault.data.repository.MediaRepository
import com.demon.streamvault.data.repository.SearchResults
import com.demon.streamvault.data.sync.SyncScheduler
import com.demon.streamvault.data.util.LocaleSanitizer
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class IptvViewModel @Inject constructor(
    private val repository: MediaRepository,
    @ApplicationContext private val appContext: Context,
    private val downloadRepository: DownloadRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(IptvUiState())
    val uiState: StateFlow<IptvUiState> = _uiState.asStateFlow()

    private val _syncInProgress = MutableStateFlow<Map<Long, Boolean>>(emptyMap())
    val syncInProgress: StateFlow<Map<Long, Boolean>> = _syncInProgress.asStateFlow()

    val services: StateFlow<List<ServiceAccount>> = repository.observeServices()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val selectedService: StateFlow<ServiceAccount?> = repository.observeSelectedService()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val isLoggedIn: Flow<Boolean> =
        repository.observeEnabledServices().map { list ->
            list.any { it.status == ServiceStatus.CONNECTED }
        }

    private val syncScheduler = SyncScheduler(appContext)

    private val _downloadUnlocked = MutableStateFlow(
        appContext.getSharedPreferences("download_prefs", Context.MODE_PRIVATE)
            .getBoolean(KEY_DOWNLOAD_UNLOCKED, false)
    )
    val downloadUnlocked: StateFlow<Boolean> = _downloadUnlocked.asStateFlow()
    val downloads: StateFlow<List<DownloadItem>> = downloadRepository.downloads

    private val billingManager = BillingManager(appContext) { unlockDownloads() }
    val downloadPriceText: StateFlow<String?> = billingManager.priceText
    val billingReady: StateFlow<Boolean> = billingManager.isReady
    val billingProcessing: StateFlow<Boolean> = billingManager.isProcessing
    val billingError: StateFlow<String?> = billingManager.lastError

    init {
        billingManager.start()
        syncScheduler.schedulePeriodicSync()
    }

    fun setSelectedService(id: Long?) {
        repository.setSelectedService(id)
    }

    fun addXtreamService(serverUrl: String, username: String, password: String, name: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val normalizedServerUrl = LocaleSanitizer.normalizeDigitsToAscii(serverUrl.trim())
            val normalizedUsername = LocaleSanitizer.normalizeDigitsToAscii(username.trim())
            val normalizedPassword = LocaleSanitizer.normalizeDigitsToAscii(password)
            val account = ServiceAccount(
                providerType = "XTREAM",
                name = name.ifBlank { "Xtream Service" },
                baseUrl = UrlNormalizer.normalizeXtreamBaseUrl(normalizedServerUrl),
                username = normalizedUsername,
                password = normalizedPassword,
                status = ServiceStatus.DISCONNECTED
            )
            val id = repository.addService(account)
            repository.setSelectedService(id)
            val result = repository.connectService(id)
            if (result.isSuccess) {
                syncScheduler.enqueueOneTimeSync(id)
                _uiState.value = _uiState.value.copy(isLoading = false)
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = result.exceptionOrNull()?.message ?: "Connection failed"
                )
            }
        }
    }

    fun addM3uService(url: String, name: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val normalizedUrl = LocaleSanitizer.normalizeDigitsToAscii(url.trim())
            val account = ServiceAccount(
                providerType = "M3U",
                name = name.ifBlank { "M3U Playlist" },
                baseUrl = normalizedUrl,
                status = ServiceStatus.DISCONNECTED
            )
            val id = repository.addService(account)
            repository.setSelectedService(id)
            val result = repository.connectService(id)
            if (result.isSuccess) {
                syncScheduler.enqueueOneTimeSync(id)
                _uiState.value = _uiState.value.copy(isLoading = false)
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = result.exceptionOrNull()?.message ?: "M3U validation failed"
                )
            }
        }
    }

    fun updateService(account: ServiceAccount) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateService(account)
        }
    }

    fun connectService(id: Long) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val result = repository.connectService(id)
            if (result.isSuccess) {
                syncScheduler.enqueueOneTimeSync(id)
                _uiState.value = _uiState.value.copy(isLoading = false)
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = result.exceptionOrNull()?.message ?: "Connection failed"
                )
            }
        }
    }

    fun disconnectService(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.disconnectService(id)
        }
    }

    fun deleteService(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteService(id)
        }
    }

    fun setServiceEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setServiceEnabled(id, enabled)
        }
    }

    fun syncSelectedService() {
        val service = selectedService.value ?: return
        syncScheduler.enqueueOneTimeSync(service.id)
    }

    fun syncService(id: Long) {
        syncScheduler.enqueueOneTimeSync(id)
    }

    fun syncServiceNow(id: Long, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            setSyncInProgress(id, true)
            val result = try {
                repository.syncServiceNow(id)
            } finally {
                setSyncInProgress(id, false)
            }
            onResult(result)
        }
    }

    fun syncServiceTypeNow(type: ContentType, onResult: (Result<Unit>) -> Unit) {
        val service = selectedService.value ?: return
        viewModelScope.launch {
            setSyncInProgress(service.id, true)
            val result = try {
                repository.syncServiceTypeNow(service.id, type)
            } finally {
                setSyncInProgress(service.id, false)
            }
            onResult(result)
        }
    }

    fun syncAllServices() {
        syncScheduler.enqueueOneTimeSync(null)
    }

    fun getCategories(type: ContentType): Flow<List<Category>> =
        selectedService.flatMapLatest { service ->
            if (service == null) kotlinx.coroutines.flow.flowOf(emptyList())
            else repository.observeCategories(service.id, type)
        }

    fun observeServiceStats(serviceId: Long): Flow<MediaRepository.ServiceStats> =
        repository.observeServiceStats(serviceId)

    fun getPagedItems(type: ContentType, categoryId: Long?): Flow<PagingData<MediaItemEntity>> =
        selectedService.flatMapLatest { service ->
            if (service == null) kotlinx.coroutines.flow.flowOf(PagingData.empty())
            else {
                if (categoryId == null) repository.getPagedItems(service.id, type)
                else repository.getPagedItemsByCategory(service.id, type, categoryId)
            }
        }

    fun seriesPagingFlow(selectedCategoryId: StateFlow<Long?>): Flow<PagingData<MediaItemEntity>> =
        selectedService.flatMapLatest { service ->
            if (service == null) kotlinx.coroutines.flow.flowOf(PagingData.empty())
            else selectedCategoryId.flatMapLatest { categoryId ->
                if (categoryId == null) repository.getPagedItems(service.id, ContentType.SERIES)
                else repository.getPagedItemsByCategory(service.id, ContentType.SERIES, categoryId)
            }
        }

    fun getRecentlyAddedItems(type: ContentType, limit: Int = 20): Flow<PagingData<MediaItemEntity>> =
        selectedService.flatMapLatest { service ->
            if (service == null) kotlinx.coroutines.flow.flowOf(PagingData.empty())
            else repository.getRecentlyAddedItems(service.id, type, limit)
        }

    fun searchItems(type: ContentType?, query: String): Flow<PagingData<MediaItemEntity>> =
        selectedService.flatMapLatest { service ->
            if (service == null) kotlinx.coroutines.flow.flowOf(PagingData.empty())
            else repository.searchItems(service.id, type, query)
        }

    fun observeSearchResults(query: String, limit: Int = 20): Flow<SearchResults> =
        selectedService.flatMapLatest { service ->
            if (service == null) flowOf(SearchResults())
            else repository.observeSearchResultsSimple(service.id, query.trim(), limit)
        }

    fun observeSearchByType(
        type: ContentType,
        query: String,
        limit: Int = 100
    ): Flow<List<MediaItemEntity>> =
        selectedService.flatMapLatest { service ->
            if (service == null) flowOf(emptyList())
            else repository.observeSearchByType(service.id, type, query.trim(), limit)
        }

    fun observeItem(mediaItemId: Long): Flow<MediaItemEntity?> = repository.observeItem(mediaItemId)

    suspend fun getItem(mediaItemId: Long): MediaItemEntity? = repository.getItem(mediaItemId)

    suspend fun getLastWatchedEpisodeForSeries(seriesItemId: Long): MediaItemEntity? =
        repository.getLastWatchedEpisodeForSeries(seriesItemId)

    suspend fun getLatestEpisodeForSeries(seriesItemId: Long): MediaItemEntity? =
        repository.getLatestEpisodeForSeries(seriesItemId)

    fun observeEpisodes(seriesItemId: Long): Flow<List<MediaItemEntity>> =
        repository.observeEpisodes(seriesItemId)

    fun observeSeriesHistory(): Flow<List<MediaItemEntity>> =
        selectedService.flatMapLatest { service ->
            if (service == null) kotlinx.coroutines.flow.flowOf(emptyList())
            else repository.observeSeriesHistory(service.id)
        }

    fun refreshEpisodesForSeries(seriesItem: MediaItemEntity) {
        val service = selectedService.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            repository.refreshEpisodesForSeries(service.id, seriesItem)
        }
    }

    fun observeSources(mediaItemId: Long) = repository.observeSources(mediaItemId)

    suspend fun resolveStreamForItem(mediaItemId: Long) =
        repository.resolveStreamForItem(mediaItemId)

    fun observeFavoriteItems(type: ContentType): Flow<List<MediaItemEntity>> =
        selectedService.flatMapLatest { service ->
            if (service == null) kotlinx.coroutines.flow.flowOf(emptyList())
            else repository.observeFavoriteItems(service.id, type)
        }

    fun observeWatchHistory(type: ContentType): Flow<List<MediaItemEntity>> =
        selectedService.flatMapLatest { service ->
            if (service == null) kotlinx.coroutines.flow.flowOf(emptyList())
            else repository.observeWatchHistory(service.id, type)
        }

    fun observeItemsByCategory(type: ContentType, categoryId: Long): Flow<List<MediaItemEntity>> =
        selectedService.flatMapLatest { service ->
            if (service == null) kotlinx.coroutines.flow.flowOf(emptyList())
            else repository.observeItemsByCategory(service.id, type, categoryId)
        }

    fun observeItems(type: ContentType): Flow<List<MediaItemEntity>> =
        selectedService.flatMapLatest { service ->
            if (service == null) kotlinx.coroutines.flow.flowOf(emptyList())
            else repository.observeItems(service.id, type)
        }

    fun toggleFavorite(item: MediaItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.toggleFavorite(item)
        }
    }

    fun updateWatchProgress(item: MediaItemEntity, position: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.recordPlaybackProgress(item, position, null)
        }
    }

    fun removeFromHistory(item: MediaItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.removeFromHistory(item.uid)
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    fun unlockDownloads() {
        if (_downloadUnlocked.value) return
        appContext.getSharedPreferences("download_prefs", Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DOWNLOAD_UNLOCKED, true).apply()
        _downloadUnlocked.value = true
    }

    fun launchDownloadPurchase(activity: Activity): Boolean {
        return billingManager.launchPurchase(activity)
    }

    fun enqueueMovieDownload(item: MediaItemEntity): Boolean {
        val url = item.primaryStreamUrl
        if (url.isNullOrBlank()) return false
        return downloadRepository.enqueueMovieDownload(item.title, url)
    }

    fun enqueueEpisodeDownloads(series: MediaItemEntity, episodes: List<MediaItemEntity>): Int {
        if (episodes.isEmpty()) return 0
        var count = 0
        episodes.forEach { ep ->
            val url = ep.primaryStreamUrl
            if (!url.isNullOrBlank()) {
                val label = "S${ep.season ?: 0}E${ep.episodeNum ?: 0} ${ep.title}"
                if (downloadRepository.enqueueEpisodeDownload(series.title, label, url)) {
                    count++
                }
            }
        }
        return count
    }

    fun getDownloadItems(): List<DownloadItem> = downloadRepository.downloads.value

    fun getDownloadUri(id: String): Uri? = downloadRepository.getDownloadUri(id)
    fun getDownloadDirectoryUri(): Uri? = downloadRepository.getDownloadDirectoryUri()
    fun setDownloadDirectoryUri(uri: Uri?) = downloadRepository.setDownloadDirectoryUri(uri)

    fun stopDownload(id: String): Boolean = downloadRepository.stopDownload(id)

    fun cancelDownload(id: String): Boolean = downloadRepository.cancelDownload(id)

    fun retryDownload(id: String): Boolean = downloadRepository.retryDownload(id)

    fun getRunningDownloadCount(): Int = downloadRepository.getRunningCount()

    fun getMaxConcurrentDownloads(): Int = downloadRepository.getMaxConcurrent()

    fun setMaxConcurrentDownloads(value: Int) {
        downloadRepository.setMaxConcurrent(value)
    }

    companion object {
        private const val KEY_DOWNLOAD_UNLOCKED = "download_unlocked"
    }

    private fun setSyncInProgress(serviceId: Long, inProgress: Boolean) {
        _syncInProgress.value = _syncInProgress.value.toMutableMap().apply {
            if (inProgress) put(serviceId, true) else remove(serviceId)
        }
    }
}

data class IptvUiState(
    val isLoading: Boolean = false,
    val error: String? = null
)
