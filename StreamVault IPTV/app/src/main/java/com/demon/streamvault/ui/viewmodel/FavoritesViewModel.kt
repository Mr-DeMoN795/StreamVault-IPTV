package com.demon.streamvault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.MediaItemEntity
import com.demon.streamvault.data.repository.MediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val repository: MediaRepository
) : ViewModel() {
    fun favoritesPaging(serviceId: Long, types: List<ContentType>): Flow<PagingData<MediaItemEntity>> =
        repository.pagingFavorites(serviceId, types)

    fun onHeartClick(item: MediaItemEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(item)
        }
    }
}
