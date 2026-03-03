package com.demon.streamvault.data.download

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadRepository @Inject constructor(
    @ApplicationContext private val appContext: Context
) {
    private val downloadPrefs = appContext.getSharedPreferences("download_prefs", Context.MODE_PRIVATE)
    private val _downloads = MutableStateFlow(loadDownloadsFromPrefs())
    val downloads: StateFlow<List<DownloadItem>> = _downloads.asStateFlow()
    private val downloadJobs = mutableMapOf<String, kotlinx.coroutines.Job>()
    private val httpClient = OkHttpClient.Builder()
        .retryOnConnectionFailure(true)
        .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var persistJob: kotlinx.coroutines.Job? = null

    fun enqueueMovieDownload(name: String, url: String): Boolean {
        val extension = guessExtensionFromUrl(url) ?: "mp4"
        val fileName = buildFileName(name, extension)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.lowercase(Locale.ROOT))
        return startDownload(url, "Movie: $name", fileName, mime)
    }

    fun enqueueEpisodeDownload(seriesName: String, label: String, url: String): Boolean {
        val extension = guessExtensionFromUrl(url) ?: "mp4"
        val fileName = buildFileName("$seriesName - $label", extension)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.lowercase(Locale.ROOT))
        return startDownload(url, "Series: $seriesName - $label", fileName, mime)
    }

    fun getRunningCount(): Int = _downloads.value.count { it.status == DownloadStatus.RUNNING }

    fun getMaxConcurrent(): Int = 1

    fun setMaxConcurrent(value: Int) {
        downloadPrefs.edit().putInt(KEY_MAX_CONCURRENT, value).apply()
    }

    fun stopDownload(id: String): Boolean {
        downloadJobs[id]?.cancel()
        downloadJobs.remove(id)
        updateItem(id) { it.copy(status = DownloadStatus.STOPPED) }
        startNextQueued()
        return true
    }

    fun cancelDownload(id: String): Boolean {
        downloadJobs[id]?.cancel()
        downloadJobs.remove(id)
        val item = _downloads.value.firstOrNull { it.id == id }
        if (item != null) {
            runCatching { File(item.tempPath).delete() }
        }
        _downloads.value = _downloads.value.filterNot { it.id == id }
        schedulePersist()
        startNextQueued()
        return true
    }

    fun retryDownload(id: String): Boolean {
        val item = _downloads.value.firstOrNull { it.id == id } ?: return false
        return startDownload(item.url, item.title, item.fileName, item.mime, id)
    }

    fun getDownloadUri(id: String): Uri? {
        val item = _downloads.value.firstOrNull { it.id == id } ?: return null
        return item.outputUri?.let { Uri.parse(it) }
    }

    fun getDownloadDirectoryUri(): Uri? {
        val raw = downloadPrefs.getString(KEY_DOWNLOAD_DIR_URI, null).orEmpty()
        return raw.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
    }

    fun setDownloadDirectoryUri(uri: Uri?) {
        downloadPrefs.edit()
            .putString(KEY_DOWNLOAD_DIR_URI, uri?.toString().orEmpty())
            .apply()
    }

    private fun startDownload(
        url: String,
        title: String,
        fileName: String,
        mime: String?,
        existingId: String? = null,
        forceStart: Boolean = false
    ): Boolean {
        val max = getMaxConcurrent()
        val id = existingId ?: UUID.randomUUID().toString()
        val tmpDir = appContext.getExternalFilesDir("download_tmp") ?: return false
        val tempFile = File(tmpDir, "$id.part")
        val currentSize = if (tempFile.exists()) tempFile.length() else 0L

        val shouldQueue = !forceStart && max > 0 && getRunningCount() >= max
        val newStatus = if (shouldQueue) DownloadStatus.QUEUED else DownloadStatus.RUNNING
        val newItem = DownloadItem(
            id = id,
            title = title,
            status = newStatus,
            downloadedBytes = currentSize,
            totalBytes = 0L,
            outputUri = null,
            tempPath = tempFile.absolutePath,
            fileName = fileName,
            url = url,
            mime = mime
        )

        val list = _downloads.value.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx >= 0) list[idx] = newItem else list.add(0, newItem)
        _downloads.value = list
        schedulePersist()

        if (shouldQueue) {
            return true
        }

        downloadJobs[id]?.cancel()
        downloadJobs[id] = scope.launch {
            val backoff = listOf(1000L, 3000L, 7000L, 15000L, 30000L, 60000L)
            var attempt = 0
            while (currentCoroutineContext().isActive) {
                if (isStopped(id)) return@launch
                val ok = try {
                    downloadOnce(id, url, fileName, mime, tempFile)
                } catch (e: CancellationException) {
                    return@launch
                }
                if (ok) return@launch
                if (isStopped(id)) return@launch
                if (attempt >= backoff.lastIndex) {
                    markFailed(id)
                    return@launch
                }
                kotlinx.coroutines.delay(backoff[attempt])
                attempt++
            }
        }
        return true
    }

    private suspend fun downloadOnce(
        id: String,
        url: String,
        fileName: String,
        mime: String?,
        tempFile: File
    ): Boolean {
        val currentSize = if (tempFile.exists()) tempFile.length() else 0L
        val requestBuilder = Request.Builder().url(url)
        if (currentSize > 0) {
            requestBuilder.addHeader("Range", "bytes=$currentSize-")
        }
        val response = runCatching { httpClient.newCall(requestBuilder.build()).execute() }.getOrNull() ?: return false
        if (!response.isSuccessful) {
            if (response.code == 416) {
                // Range not satisfiable; reset and retry from start.
                response.close()
                tempFile.delete()
                updateProgressByTemp(tempFile, 0L, 0L)
                return false
            }
            response.close()
            return false
        }
        val body = response.body ?: return false

        val code = response.code
        val contentLength = body.contentLength()
        val append = currentSize > 0 && code == 206
        val total = if (append && contentLength > 0) currentSize + contentLength else contentLength
        if (!append && currentSize > 0) {
            tempFile.delete()
            updateProgressByTemp(tempFile, 0L, total)
        }

        val raf = RandomAccessFile(tempFile, "rw")
        if (append) {
            raf.seek(currentSize)
        } else {
            raf.setLength(0)
        }

        val buffer = ByteArray(8192)
        var downloaded = if (append) currentSize else 0L
        var lastPersist = 0L
        val input = body.byteStream()
        try {
            while (true) {
                if (!currentCoroutineContext().isActive || isStopped(id)) throw CancellationException()
                val read = input.read(buffer)
                if (read == -1) break
                raf.write(buffer, 0, read)
                downloaded += read
                val now = System.currentTimeMillis()
                if (now - lastPersist > 700) {
                    updateProgressByTemp(tempFile, downloaded, total)
                    lastPersist = now
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            return false
        } finally {
            runCatching { raf.close() }
            runCatching { input.close() }
        }

        updateProgressByTemp(tempFile, downloaded, total)
        val outUri = publishToMovies(tempFile, fileName, mime)
        return if (outUri != null) {
            val item = _downloads.value.firstOrNull { it.tempPath == tempFile.absolutePath }
            if (item != null) {
                markCompleted(item.id, downloaded, total, outUri.toString())
            }
            true
        } else {
            false
        }
    }

    private fun updateProgressByTemp(tempFile: File, downloaded: Long, total: Long) {
        val item = _downloads.value.firstOrNull { it.tempPath == tempFile.absolutePath } ?: return
        updateProgress(item.id, downloaded, total)
    }

    private fun updateProgress(id: String, downloaded: Long, total: Long) {
        updateItem(id, persist = false) {
            if (it.status == DownloadStatus.STOPPED) it
            else it.copy(downloadedBytes = downloaded, totalBytes = total, status = DownloadStatus.RUNNING)
        }
    }

    private fun markCompleted(id: String, downloaded: Long, total: Long, outputUri: String) {
        updateItem(id) {
            it.copy(
                downloadedBytes = downloaded,
                totalBytes = total,
                status = DownloadStatus.COMPLETED,
                outputUri = outputUri
            )
        }
        downloadJobs.remove(id)
        startNextQueued()
    }

    private fun markFailed(id: String) {
        updateItem(id) { it.copy(status = DownloadStatus.FAILED) }
        downloadJobs.remove(id)
        startNextQueued()
    }

    private fun updateItem(
        id: String,
        persist: Boolean = true,
        update: (DownloadItem) -> DownloadItem
    ) {
        val updated = _downloads.value.map { if (it.id == id) update(it) else it }
        _downloads.value = updated
        if (persist) {
            schedulePersist()
        }
    }

    private fun isStopped(id: String): Boolean =
        _downloads.value.firstOrNull { it.id == id }?.status == DownloadStatus.STOPPED

    private fun startNextQueued() {
        val max = getMaxConcurrent()
        if (max <= 0) return
        val running = getRunningCount()
        if (running >= max) return
        val next = _downloads.value.firstOrNull { it.status == DownloadStatus.QUEUED } ?: return
        startDownload(next.url, next.title, next.fileName, next.mime, next.id, forceStart = true)
    }

    private fun publishToMovies(tempFile: File, fileName: String, mime: String?): Uri? {
        val customDir = getDownloadDirectoryUri()
        if (customDir != null) {
            val docDir = DocumentFile.fromTreeUri(appContext, customDir)
            if (docDir != null && docDir.canWrite()) {
                val outDoc = docDir.createFile(mime ?: "video/*", fileName)
                if (outDoc != null) {
                    val outStream = appContext.contentResolver.openOutputStream(outDoc.uri)
                    if (outStream != null) {
                        outStream.use { out ->
                            FileInputStream(tempFile).use { input ->
                                input.copyTo(out)
                            }
                        }
                        tempFile.delete()
                        return outDoc.uri
                    }
                }
            }
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime ?: "video/*")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MOVIES)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = appContext.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(tempFile).use { input ->
                    input.copyTo(out)
                }
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            tempFile.delete()
            uri
        } else {
            val moviesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            if (!moviesDir.exists()) {
                moviesDir.mkdirs()
            }
            val dest = File(moviesDir, fileName)
            runCatching {
                tempFile.copyTo(dest, overwrite = true)
                tempFile.delete()
                FileProvider.getUriForFile(
                    appContext,
                    "${appContext.packageName}.fileprovider",
                    dest
                )
            }.getOrNull()
        }
    }

    private fun loadDownloadsFromPrefs(): List<DownloadItem> {
        return runCatching {
            val raw = downloadPrefs.getString(KEY_DOWNLOAD_STATE, "[]") ?: "[]"
            val arr = JSONObject("{\"items\":$raw}").getJSONArray("items")
            val list = ArrayList<DownloadItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val status = DownloadStatus.valueOf(obj.optString("status", DownloadStatus.STOPPED.name))
                val safeStatus = if (status == DownloadStatus.RUNNING) DownloadStatus.STOPPED else status
                list.add(
                    DownloadItem(
                        id = obj.optString("id"),
                        title = obj.optString("title"),
                        status = safeStatus,
                        downloadedBytes = obj.optLong("downloadedBytes", 0L),
                        totalBytes = obj.optLong("totalBytes", 0L),
                        outputUri = obj.optString("outputUri").ifBlank { null },
                        tempPath = obj.optString("tempPath"),
                        fileName = obj.optString("fileName"),
                        url = obj.optString("url"),
                        mime = obj.optString("mime").ifBlank { null }
                    )
                )
            }
            list
        }.getOrElse { emptyList() }
    }

    private fun schedulePersist() {
        persistJob?.cancel()
        persistJob = scope.launch {
            kotlinx.coroutines.delay(500)
            persistDownloads()
        }
    }

    private fun persistDownloads() {
        val arr = org.json.JSONArray()
        _downloads.value.forEach { item ->
            val obj = JSONObject()
                .put("id", item.id)
                .put("title", item.title)
                .put("status", item.status.name)
                .put("downloadedBytes", item.downloadedBytes)
                .put("totalBytes", item.totalBytes)
                .put("outputUri", item.outputUri ?: "")
                .put("tempPath", item.tempPath)
                .put("fileName", item.fileName)
                .put("url", item.url)
                .put("mime", item.mime ?: "")
            arr.put(obj)
        }
        downloadPrefs.edit().putString(KEY_DOWNLOAD_STATE, arr.toString()).apply()
    }

    private fun buildFileName(title: String, extension: String): String {
        val cleaned = title
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "video" }
        return "$cleaned.$extension"
    }

    private fun guessExtensionFromUrl(url: String): String? {
        val last = Uri.parse(url).lastPathSegment ?: return null
        val raw = last.substringAfterLast('.', "")
        val clean = raw.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
        return clean.takeIf { it.isNotBlank() && it.length <= 5 }
    }

    private companion object {
        private const val KEY_DOWNLOAD_STATE = "download_state"
        private const val KEY_MAX_CONCURRENT = "download_max_concurrent"
        private const val KEY_DOWNLOAD_DIR_URI = "download_dir_uri"
    }
}

enum class DownloadStatus {
    RUNNING,
    QUEUED,
    STOPPED,
    FAILED,
    COMPLETED
}

data class DownloadItem(
    val id: String,
    val title: String,
    val status: DownloadStatus,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val outputUri: String?,
    val tempPath: String,
    val fileName: String,
    val url: String,
    val mime: String?
)
