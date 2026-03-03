package com.demon.streamvault.data.settings

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ServiceSelectionStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("service_selection", Context.MODE_PRIVATE)

    fun observeSelectedServiceId(): Flow<Long?> = callbackFlow {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_SELECTED) trySend(getSelectedServiceId())
        }
        trySend(getSelectedServiceId())
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun getSelectedServiceId(): Long? {
        val v = try {
            prefs.getLong(KEY_SELECTED, -1L)
        } catch (_: ClassCastException) {
            prefs.getInt(KEY_SELECTED, -1).toLong()
        }
        return v.takeIf { it > 0L }
    }

    fun setSelectedServiceId(id: Long?) {
        if (id == null || id <= 0L) {
            prefs.edit().remove(KEY_SELECTED).apply()
        } else {
            prefs.edit().putLong(KEY_SELECTED, id).apply()
        }
    }

    companion object {
        private const val KEY_SELECTED = "selected_service_id"
    }
}
