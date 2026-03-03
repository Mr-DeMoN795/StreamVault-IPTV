package com.demon.streamvault.data.settings

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class M3uSettingsRepository @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _url = MutableStateFlow(prefs.getString(KEY_URL, null))
    val url: StateFlow<String?> = _url.asStateFlow()

    fun setUrl(value: String?) {
        val trimmed = value?.trim()?.takeIf { it.isNotBlank() }
        prefs.edit().putString(KEY_URL, trimmed).apply()
        _url.value = trimmed
    }

    fun getUrl(): String? = prefs.getString(KEY_URL, null)

    private companion object {
        private const val PREFS_NAME = "m3u_prefs"
        private const val KEY_URL = "m3u_url"
    }
}
