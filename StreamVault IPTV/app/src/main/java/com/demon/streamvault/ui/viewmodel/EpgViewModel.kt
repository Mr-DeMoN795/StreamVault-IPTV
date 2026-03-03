package com.demon.streamvault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.EpgProgram
import com.demon.streamvault.data.model.MediaItemEntity
import com.demon.streamvault.data.repository.MediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class EpgViewModel @Inject constructor(
    private val repo: MediaRepository
) : ViewModel() {

    val channels: StateFlow<List<MediaItemEntity>> = repo.observeSelectedService()
        .flatMapLatest { service ->
            if (service == null) kotlinx.coroutines.flow.flowOf(emptyList())
            else repo.observeItems(service.id, ContentType.LIVE)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedChannel = MutableStateFlow<MediaItemEntity?>(null)
    val selectedChannel: StateFlow<MediaItemEntity?> = _selectedChannel.asStateFlow()

    private val _epg = MutableStateFlow<List<EpgProgram>>(emptyList())
    val epg: StateFlow<List<EpgProgram>> = _epg.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun selectChannel(channel: MediaItemEntity) {
        _selectedChannel.value = channel
        loadEpg(channel)
    }

    fun refresh() {
        _selectedChannel.value?.let { loadEpg(it) }
    }

    private fun loadEpg(channel: MediaItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            _isLoading.value = true
            _error.value = null
            val service = repo.getSelectedService()
            if (service == null) {
                _epg.value = emptyList()
                _error.value = "No service selected"
                _isLoading.value = false
                return@launch
            }

            runCatching { repo.refreshEpgForChannel(service.id, channel) }
                .onFailure { _error.value = it.message ?: "Failed to load EPG" }

            _epg.value = repo.getEpgPrograms(channel.uid)
            _isLoading.value = false
        }
    }
}
