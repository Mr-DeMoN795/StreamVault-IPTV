package com.demon.streamvault.data.diagnostics

import android.content.Context

/**
 * Lightweight debug diagnostics stores.
 *
 * We keep these as SharedPreferences so:
 * - no Room schema changes
 * - values survive process restarts
 * - no Hilt wiring required from Composables (Player, Settings)
 */
object PlaybackDiagnosticsStore {
    private const val PREFS = "playback_diagnostics"
    private const val KEY_LAST_URL = "last_playback_url"
    private const val KEY_LAST_EXT = "last_playback_container_ext"
    private const val KEY_LAST_ERROR = "last_playback_error"
    private const val KEY_LAST_UPDATED_AT = "last_playback_updated_at"

    fun setLastPlayback(context: Context, url: String?, containerExtension: String?) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_LAST_URL, url)
            .putString(KEY_LAST_EXT, containerExtension)
            .putLong(KEY_LAST_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun setLastPlaybackError(context: Context, error: String?) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_LAST_ERROR, error)
            .putLong(KEY_LAST_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun getLastPlaybackUrl(context: Context): String? =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LAST_URL, null)

    fun getLastPlaybackContainerExt(context: Context): String? =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LAST_EXT, null)

    fun getLastPlaybackError(context: Context): String? =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LAST_ERROR, null)
}

object BackupDiagnosticsStore {
    private const val PREFS = "backup_diagnostics"
    private const val KEY_LAST_BACKUP_ZIP_SIZE = "last_backup_zip_size"
    private const val KEY_LAST_RESTORE_RESULT = "last_restore_result"
    private const val KEY_LAST_UPDATED_AT = "last_backup_updated_at"

    fun setLastBackupZipSize(context: Context, sizeBytes: Long) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_LAST_BACKUP_ZIP_SIZE, sizeBytes)
            .putLong(KEY_LAST_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun setLastRestoreResult(context: Context, result: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_LAST_RESTORE_RESULT, result)
            .putLong(KEY_LAST_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun getLastBackupZipSize(context: Context): Long? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Backward-compatible read:
        // Older versions stored this as Int (putInt). Reading it as Long would crash with
        // "Integer cannot be cast to Long". So we tolerate both types.
        val v: Long = try {
            prefs.getLong(KEY_LAST_BACKUP_ZIP_SIZE, -1L)
        } catch (_: ClassCastException) {
            prefs.getInt(KEY_LAST_BACKUP_ZIP_SIZE, -1).toLong()
        }
        return v.takeIf { it >= 0L }
    }

    fun getLastRestoreResult(context: Context): String? =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LAST_RESTORE_RESULT, null)
}

/**
 * Stores a snapshot of DB counts right after a successful sync.
 * This lets Diagnostics show sync information without depending on IptvViewModel/UI state.
 */
object SyncDiagnosticsStore {
    private const val PREFS = "sync_diagnostics"
    private const val KEY_LIVE_CATS = "live_cats"
    private const val KEY_LIVE = "live"
    private const val KEY_VOD_CATS = "vod_cats"
    private const val KEY_MOVIES = "movies"
    private const val KEY_SERIES_CATS = "series_cats"
    private const val KEY_SERIES = "series"
    private const val KEY_EPISODES = "episodes"
    private const val KEY_UPDATED_AT = "updated_at"

    data class Counts(
        val liveCats: Int,
        val live: Int,
        val vodCats: Int,
        val movies: Int,
        val seriesCats: Int,
        val series: Int,
        val episodes: Int,
        val updatedAtMillis: Long
    )

    fun setCounts(context: Context, c: com.demon.streamvault.data.repository.MediaRepository.SyncDiagnosticsCounts) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt(KEY_LIVE_CATS, c.liveCats)
            .putInt(KEY_LIVE, c.live)
            .putInt(KEY_VOD_CATS, c.movieCats)
            .putInt(KEY_MOVIES, c.movies)
            .putInt(KEY_SERIES_CATS, c.seriesCats)
            .putInt(KEY_SERIES, c.series)
            .putInt(KEY_EPISODES, c.episodes)
            .putLong(KEY_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun getCounts(context: Context): Counts? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val updatedAt = try {
            prefs.getLong(KEY_UPDATED_AT, -1L)
        } catch (_: ClassCastException) {
            // safety if older builds stored as Int
            prefs.getInt(KEY_UPDATED_AT, -1).toLong()
        }
        if (updatedAt <= 0L) return null

        fun readInt(key: String): Int = try {
            prefs.getInt(key, 0)
        } catch (_: ClassCastException) {
            // if stored as Long in some build, tolerate it
            prefs.getLong(key, 0L).toInt()
        }

        return Counts(
            liveCats = readInt(KEY_LIVE_CATS),
            live = readInt(KEY_LIVE),
            vodCats = readInt(KEY_VOD_CATS),
            movies = readInt(KEY_MOVIES),
            seriesCats = readInt(KEY_SERIES_CATS),
            series = readInt(KEY_SERIES),
            episodes = readInt(KEY_EPISODES),
            updatedAtMillis = updatedAt
        )
    }
}
