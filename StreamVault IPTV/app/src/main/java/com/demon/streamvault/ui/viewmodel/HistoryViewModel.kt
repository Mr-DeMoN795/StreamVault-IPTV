package com.demon.streamvault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.MediaItemEntity
import com.demon.streamvault.data.repository.MediaRepository
import com.demon.streamvault.data.repository.PlaybackTarget
import com.demon.streamvault.data.repository.SeriesContinueWatchingItem
import com.demon.streamvault.data.repository.SeriesHistoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val repository: MediaRepository,
    private val seriesHistoryRepository: SeriesHistoryRepository
) : ViewModel() {
    fun historyPaging(serviceId: Long, types: List<ContentType>): Flow<PagingData<MediaItemEntity>> =
        repository.pagingHistory(serviceId, types)

    fun seriesHistoryPaging(serviceId: Long): Flow<PagingData<MediaItemEntity>> =
        repository.pagingSeriesHistory(serviceId)

    fun observeSeriesContinueWatching(serviceId: Long): Flow<List<SeriesContinueWatchingItem>> =
        seriesHistoryRepository.observeByService(serviceId)

    suspend fun resolveSeriesPlaybackTarget(serviceId: Long, seriesId: Long): PlaybackTarget? =
        seriesHistoryRepository.resolvePlaybackTarget(serviceId, seriesId)

    fun removeSeries(serviceId: Long, seriesId: Long) {
        viewModelScope.launch {
            seriesHistoryRepository.delete(serviceId, seriesId)
        }
    }

    fun remove(item: MediaItemEntity) {
        viewModelScope.launch {
            repository.removeFromHistory(item.uid)
        }
    }
}
