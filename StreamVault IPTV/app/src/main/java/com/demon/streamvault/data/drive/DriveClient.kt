package com.demon.streamvault.data.drive

import android.accounts.Account
import android.content.Context
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import dagger.hilt.android.qualifiers.ApplicationContext
import com.google.api.client.http.FileContent
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.model.File
import com.google.api.services.drive.model.FileList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.util.Collections
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DriveClient @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val driveScope = "https://www.googleapis.com/auth/drive.file"
    private var driveService: Drive? = null
    private var backupFolderId: String? = null
    private val connectTimeoutMs = 30_000
    private val readTimeoutMs = 120_000

    /**
     * Initialize Drive using a real Android [Account].
     *
     * Some devices/ROMs get flaky when only an email string is used, showing
     * invisible auth activities or never completing sign-in.
     */
    fun initialize(account: Account, accessToken: String? = null) {
        val credential = GoogleAccountCredential.usingOAuth2(
            context,
            Collections.singletonList(driveScope)
        )
        // Always prefer setting a real Account object.
        credential.selectedAccount = account
        
        // Note: GoogleAccountCredential handles token refresh automatically.
        // The accessToken parameter is kept for compatibility with older code paths.

        driveService = Drive.Builder(
            NetHttpTransport(),
            GsonFactory.getDefaultInstance()
        ) { request ->
            credential.initialize(request)
            request.connectTimeout = connectTimeoutMs
            request.readTimeout = readTimeoutMs
        }
            .setApplicationName("StreamVault IPTV")
            .build()
    }

    // Backwards-compatible init for older call sites.
    fun initialize(accountEmail: String, accessToken: String? = null) {
        initialize(Account(accountEmail, "com.google"), accessToken)
    }

    suspend fun ensureBackupFolder(): String = withContext(Dispatchers.IO) {
        if (backupFolderId != null) {
            return@withContext backupFolderId!!
        }

        val folderName = "StreamVault Backups"
        val service = driveService ?: throw IllegalStateException("Drive service not initialized")

        // Search for existing folder
        val query = "name='$folderName' and mimeType='application/vnd.google-apps.folder' and trashed=false"
        val result: FileList = service.files().list()
            .setQ(query)
            .setSpaces("drive")
            .setFields("files(id, name)")
            .execute()

        if (result.files.isNotEmpty()) {
            backupFolderId = result.files[0].id
            return@withContext backupFolderId!!
        }

        // Create folder if not found
        val folderMetadata = File()
        folderMetadata.name = folderName
        folderMetadata.mimeType = "application/vnd.google-apps.folder"

        val folder = service.files().create(folderMetadata)
            .setFields("id")
            .execute()

        backupFolderId = folder.id
        return@withContext folder.id
    }

    suspend fun uploadFile(localFile: java.io.File, fileName: String): String = withContext(Dispatchers.IO) {
        val service = driveService ?: throw IllegalStateException("Drive service not initialized")
        val folderId = ensureBackupFolder()

        val fileMetadata = File()
        fileMetadata.name = fileName
        fileMetadata.parents = Collections.singletonList(folderId)

        val mediaContent = FileContent("application/zip", localFile)
        val file = service.files().create(fileMetadata, mediaContent)
            .setFields("id, name, createdTime")
            .execute()

        return@withContext file.id
    }

    suspend fun listBackups(): List<BackupFile> = withContext(Dispatchers.IO) {
        val service = driveService ?: throw IllegalStateException("Drive service not initialized")
        val folderId = ensureBackupFolder()

        val query = "'$folderId' in parents and mimeType='application/zip' and trashed=false"
        val result: FileList = service.files().list()
            .setQ(query)
            .setOrderBy("createdTime desc")
            .setFields("files(id, name, createdTime, size, quotaBytesUsed)")
            .execute()

        return@withContext result.files.map { file ->
            var sizeBytes = when {
                file.size != null -> file.size!!.toLong()
                file.quotaBytesUsed != null -> file.quotaBytesUsed!!.toLong()
                else -> 0L
            }
            // Some Drive list responses omit size; fetch per-file metadata as fallback.
            if (sizeBytes <= 0L) {
                runCatching {
                    val meta = service.files().get(file.id)
                        .setFields("size, quotaBytesUsed")
                        .execute()
                    sizeBytes = when {
                        meta.size != null -> meta.size!!.toLong()
                        meta.quotaBytesUsed != null -> meta.quotaBytesUsed!!.toLong()
                        else -> 0L
                    }
                }
            }
            BackupFile(
                id = file.id,
                name = file.name,
                createdTime = file.createdTime?.value ?: 0,
                size = sizeBytes
            )
        }
    }

    suspend fun downloadFile(fileId: String, outputFile: java.io.File) = withContext(Dispatchers.IO) {
        val service = driveService ?: throw IllegalStateException("Drive service not initialized")
        
        val outputStream = FileOutputStream(outputFile)
        service.files().get(fileId).executeMediaAndDownloadTo(outputStream)
        outputStream.close()
    }

    suspend fun deleteFile(fileId: String) = withContext(Dispatchers.IO) {
        val service = driveService ?: throw IllegalStateException("Drive service not initialized")
        service.files().delete(fileId).execute()
    }

    suspend fun keepLatestBackups(maxBackups: Int = 3) = withContext(Dispatchers.IO) {
        val backups = listBackups()
        if (backups.size > maxBackups) {
            backups.drop(maxBackups).forEach { backup ->
                deleteFile(backup.id)
            }
        }
    }

    fun isInitialized(): Boolean = driveService != null
}

data class BackupFile(
    val id: String,
    val name: String,
    val createdTime: Long,
    val size: Long
)
