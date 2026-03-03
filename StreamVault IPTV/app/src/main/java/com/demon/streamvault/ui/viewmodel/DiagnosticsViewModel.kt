package com.demon.streamvault.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.demon.streamvault.data.api.ApiError
import com.demon.streamvault.data.api.ApiErrorTracker
import com.demon.streamvault.data.dao.CategoryDao
import com.demon.streamvault.data.dao.FavoriteDao
import com.demon.streamvault.data.dao.MediaItemDao
import com.demon.streamvault.data.dao.ServiceAccountDao
import com.demon.streamvault.data.dao.WatchHistoryDao
import com.demon.streamvault.data.diagnostics.BackupDiagnosticsStore
import com.demon.streamvault.data.diagnostics.PlaybackDiagnosticsStore
import com.demon.streamvault.data.diagnostics.SyncDiagnosticsStore
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.sync.SyncTimestampManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class DiagnosticsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val serviceDao: ServiceAccountDao,
    private val categoryDao: CategoryDao,
    private val mediaItemDao: MediaItemDao,
    private val favoriteDao: FavoriteDao,
    private val watchHistoryDao: WatchHistoryDao,
    private val syncTimestampManager: SyncTimestampManager,
    private val apiErrorTracker: ApiErrorTracker
) : ViewModel() {
    private val _diagnostics = MutableStateFlow(DiagnosticsState())
    val diagnostics: StateFlow<DiagnosticsState> = _diagnostics.asStateFlow()

    fun refreshDiagnostics() {
        viewModelScope.launch {
            val state = withContext(Dispatchers.IO) {
                try {
                    val service = serviceDao.getFirstEnabled()
                    val serviceId = service?.id ?: -1L

                    val lastSyncTime = syncTimestampManager.getLastSyncTimeSync()
                    val syncTimeFormatted = lastSyncTime?.let {
                        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(it))
                    } ?: "Never"

                    val syncCounts = SyncDiagnosticsStore.getCounts(appContext)
                    val syncCountsTimeFormatted = syncCounts?.updatedAtMillis?.let {
                        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(it))
                    }

                    DiagnosticsState(
                        isLoggedIn = service != null,
                        serverUrl = service?.baseUrl,
                        username = service?.username,
                        liveChannelsCount = if (serviceId > 0L) mediaItemDao.countByType(serviceId, ContentType.LIVE) else 0,
                        moviesCount = if (serviceId > 0L) mediaItemDao.countByType(serviceId, ContentType.MOVIE) else 0,
                        seriesCount = if (serviceId > 0L) mediaItemDao.countByType(serviceId, ContentType.SERIES) else 0,
                        episodesCount = if (serviceId > 0L) mediaItemDao.countByType(serviceId, ContentType.EPISODE) else 0,
                        categoriesCount = if (serviceId > 0L) {
                            categoryDao.countByType(serviceId, ContentType.LIVE) +
                                categoryDao.countByType(serviceId, ContentType.MOVIE) +
                                categoryDao.countByType(serviceId, ContentType.SERIES)
                        } else 0,
                        favoritesTotalCount = if (serviceId > 0L) favoriteDao.countAll(serviceId) else 0,
                        favoritesLiveCount = if (serviceId > 0L) favoriteDao.countByType(serviceId, ContentType.LIVE) else 0,
                        favoritesMoviesCount = if (serviceId > 0L) favoriteDao.countByType(serviceId, ContentType.MOVIE) else 0,
                        favoritesSeriesCount = if (serviceId > 0L) favoriteDao.countByType(serviceId, ContentType.SERIES) else 0,
                        historyTotalCount = if (serviceId > 0L) watchHistoryDao.countAll(serviceId) else 0,
                        historyLiveCount = if (serviceId > 0L) watchHistoryDao.countByType(serviceId, ContentType.LIVE) else 0,
                        historyMoviesCount = if (serviceId > 0L) watchHistoryDao.countByType(serviceId, ContentType.MOVIE) else 0,
                        historyEpisodesCount = if (serviceId > 0L) watchHistoryDao.countByType(serviceId, ContentType.EPISODE) else 0,
                        lastSyncTime = syncTimeFormatted,
                        lastSyncCountsTime = syncCountsTimeFormatted,
                        syncLiveCats = syncCounts?.liveCats,
                        syncLive = syncCounts?.live,
                        syncVodCats = syncCounts?.vodCats,
                        syncMovies = syncCounts?.movies,
                        syncSeriesCats = syncCounts?.seriesCats,
                        syncSeries = syncCounts?.series,
                        syncEpisodes = syncCounts?.episodes,
                        recentErrors = apiErrorTracker.getRecentErrors(5),
                        lastPlaybackUrl = PlaybackDiagnosticsStore.getLastPlaybackUrl(appContext),
                        lastPlaybackContainerExt = PlaybackDiagnosticsStore.getLastPlaybackContainerExt(appContext),
                        lastPlaybackError = PlaybackDiagnosticsStore.getLastPlaybackError(appContext),
                        lastBackupZipSizeBytes = BackupDiagnosticsStore.getLastBackupZipSize(appContext),
                        lastRestoreResult = BackupDiagnosticsStore.getLastRestoreResult(appContext)
                    )
                } catch (e: Exception) {
                    DiagnosticsState(
                        recentErrors = listOf(
                            ApiError(
                                endpoint = "diagnostics",
                                message = "Diagnostics failed: ${e.message}",
                                code = -1
                            )
                        ),
                        lastRestoreResult = BackupDiagnosticsStore.getLastRestoreResult(appContext)
                    )
                }
            }

            _diagnostics.value = state
        }
    }
}

data class DiagnosticsState(
    val isLoggedIn: Boolean = false,
    val serverUrl: String? = null,
    val username: String? = null,
    val liveChannelsCount: Int = 0,
    val moviesCount: Int = 0,
    val seriesCount: Int = 0,
    val episodesCount: Int = 0,
    val categoriesCount: Int = 0,
    val favoritesTotalCount: Int = 0,
    val favoritesLiveCount: Int = 0,
    val favoritesMoviesCount: Int = 0,
    val favoritesSeriesCount: Int = 0,
    val historyTotalCount: Int = 0,
    val historyLiveCount: Int = 0,
    val historyMoviesCount: Int = 0,
    val historyEpisodesCount: Int = 0,
    val lastSyncTime: String? = null,
    val lastSyncCountsTime: String? = null,
    val syncLiveCats: Int? = null,
    val syncLive: Int? = null,
    val syncVodCats: Int? = null,
    val syncMovies: Int? = null,
    val syncSeriesCats: Int? = null,
    val syncSeries: Int? = null,
    val syncEpisodes: Int? = null,
    val recentErrors: List<ApiError> = emptyList(),
    val lastPlaybackUrl: String? = null,
    val lastPlaybackContainerExt: String? = null,
    val lastPlaybackError: String? = null,
    val lastBackupZipSizeBytes: Long? = null,
    val lastRestoreResult: String? = null
)
