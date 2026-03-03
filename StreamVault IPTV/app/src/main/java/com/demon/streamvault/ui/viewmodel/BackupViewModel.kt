package com.demon.streamvault.ui.viewmodel

import android.content.Context
import android.accounts.Account
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.demon.streamvault.data.backup.BackupZipManager
import com.demon.streamvault.data.backup.RestoreResult
import com.demon.streamvault.data.diagnostics.BackupDiagnosticsStore
import com.demon.streamvault.data.drive.BackupFile
import com.demon.streamvault.data.drive.DriveClient
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import java.io.File
import javax.inject.Inject

@HiltViewModel
class BackupViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val driveClient: DriveClient,
    private val backupZipManager: BackupZipManager
) : ViewModel() {
    private val _uiState = MutableStateFlow<BackupUiState>(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    private val _backups = MutableStateFlow<List<BackupFile>>(emptyList())
    val backups: StateFlow<List<BackupFile>> = _backups.asStateFlow()

    fun initializeDrive(account: Account, accountEmail: String) {
        driveClient.initialize(account)
        _uiState.value = _uiState.value.copy(
            isSignedIn = true,
            accountEmail = accountEmail
        )
        // Do not immediately hit Drive if the token/UI flow is not ready.
        // We'll load backups after initialization to keep UI stable.
        loadBackups()
    }

    // Backwards compatibility
    fun initializeDrive(accountEmail: String) {
        initializeDrive(Account(accountEmail, "com.google"), accountEmail)
    }

    
    fun onSignInError(message: String) {
        _uiState.value = _uiState.value.copy(
            isLoading = false,
            error = message
        )
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(
            error = null,
            successMessage = null
        )
    }

fun signOut() {
        _uiState.value = BackupUiState()
        _backups.value = emptyList()
    }

    fun loadBackups() {
        viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(isLoading = true, error = null)
                val backupList = driveClient.listBackups()
                _backups.value = backupList
                _uiState.value = _uiState.value.copy(isLoading = false)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, error = e.message)
            }
        }
    }

    fun createBackup(customName: String? = null) {
        viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(isLoading = true, error = null)
                val backupFile = backupZipManager.createBackup(customName)
                
                // CRITICAL: Validate backup file before uploading
                val fileSize = backupFile.length()
                if (fileSize == 0L) {
                    backupFile.delete()
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = "Backup failed: Created file is 0 KB. Check logs for details."
                    )
                    return@launch
                }
                if (fileSize < 1024) {
                    backupFile.delete()
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = "Backup failed: Created file is too small (${fileSize} bytes). Check logs for details."
                    )
                    return@launch
                }
                
                val fileName = backupFile.name
                BackupDiagnosticsStore.setLastBackupZipSize(appContext, fileSize)
                driveClient.uploadFile(backupFile, fileName)
                driveClient.keepLatestBackups(3) // Keep only latest 3 backups
                backupFile.delete()
                loadBackups()
                val rawMb = fileSize.toDouble() / (1024.0 * 1024.0)
                val sizeMb = when {
                    fileSize <= 0L -> 0.0
                    rawMb < 0.01 -> 0.01
                    else -> rawMb
                }
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    successMessage = "Backup created successfully (${String.format(java.util.Locale.getDefault(), "%.2f", sizeMb)} MB)"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, error = e.message ?: "Backup failed")
            }
        }
    }

    fun restoreBackup(backupFile: BackupFile) {
        viewModelScope.launch {
            try {
                // Check for 0KB corrupted backup before attempting restore
                if (backupFile.size == 0L) {
                    BackupDiagnosticsStore.setLastRestoreResult(appContext, "Error: Cannot restore (0 KB backup)")
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = "Cannot restore: Backup file is corrupted (0 KB)"
                    )
                    return@launch
                }
                
                _uiState.value = _uiState.value.copy(isLoading = true, error = null)
                val tempFile = File.createTempFile("restore_", ".zip")
                try {
                    withTimeout(DRIVE_DOWNLOAD_TIMEOUT_MS) {
                        driveClient.downloadFile(backupFile.id, tempFile)
                    }
                } catch (e: TimeoutCancellationException) {
                    tempFile.delete()
                    BackupDiagnosticsStore.setLastRestoreResult(appContext, "Error: Download timeout")
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = "Download timed out. Check your connection and try again."
                    )
                    return@launch
                }
                
                // Double-check file size after download
                if (tempFile.length() == 0L) {
                    tempFile.delete()
                    BackupDiagnosticsStore.setLastRestoreResult(appContext, "Error: Downloaded backup is 0 KB")
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = "Downloaded backup file is corrupted (0 KB)"
                    )
                    return@launch
                }
                
                val result = backupZipManager.restoreFromZip(tempFile)
                tempFile.delete()
                
                when (result) {
                    is RestoreResult.Success -> {
                        BackupDiagnosticsStore.setLastRestoreResult(appContext, "Success")
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            successMessage = "Restore completed successfully. Restarting app...",
                            requiresRestart = true
                        )
                    }
                    is RestoreResult.Error -> {
                        BackupDiagnosticsStore.setLastRestoreResult(appContext, "Error: ${result.message}")
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            error = result.message
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, error = e.message)
            }
        }
    }

    fun restoreFromFile(zipFile: File) {
        viewModelScope.launch {
            try {
                // Check for 0KB corrupted backup
                if (zipFile.length() == 0L) {
                    BackupDiagnosticsStore.setLastRestoreResult(appContext, "Error: Cannot restore (0 KB zip)")
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = "Cannot restore: Backup file is corrupted (0 KB)"
                    )
                    return@launch
                }
                
                _uiState.value = _uiState.value.copy(isLoading = true, error = null)
                val result = backupZipManager.restoreFromZip(zipFile)
                
                when (result) {
                    is RestoreResult.Success -> {
                        BackupDiagnosticsStore.setLastRestoreResult(appContext, "Success")
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            successMessage = "Restore completed successfully. Restarting app...",
                            requiresRestart = true
                        )
                    }
                    is RestoreResult.Error -> {
                        BackupDiagnosticsStore.setLastRestoreResult(appContext, "Error: ${result.message}")
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            error = result.message
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, error = e.message)
            }
        }
    }
}

data class BackupUiState(
    val isSignedIn: Boolean = false,
    val accountEmail: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null,
    val requiresRestart: Boolean = false // Flag to indicate app needs restart
)

private const val DRIVE_DOWNLOAD_TIMEOUT_MS = 120_000L
