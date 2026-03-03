package com.demon.streamvault.data.sync

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncTimestampManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences("sync_prefs", Context.MODE_PRIVATE)

    fun updateLastSyncTime(timestampMs: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_SYNC_TIME, timestampMs).apply()
    }

    fun getLastSyncTimeSync(): Long? {
        val v = try {
            prefs.getLong(KEY_LAST_SYNC_TIME, 0L)
        } catch (_: ClassCastException) {
            prefs.getInt(KEY_LAST_SYNC_TIME, 0).toLong()
        }
        return v.takeIf { it > 0L }
    }

    private companion object {
        private const val KEY_LAST_SYNC_TIME = "last_sync_time"
    }
}
