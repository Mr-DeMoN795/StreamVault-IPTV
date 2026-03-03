package com.demon.streamvault.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.demon.streamvault.data.settings.AppColorOption
import com.demon.streamvault.data.settings.AppThemeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class AppThemeViewModel @Inject constructor(
    private val repository: AppThemeRepository
) : ViewModel() {

    val primary: StateFlow<androidx.compose.ui.graphics.Color> = repository.primary

    fun currentOption(): AppColorOption = repository.getPrimaryOption()

    fun setPrimary(option: AppColorOption) {
        repository.setPrimaryColor(option)
    }
}
