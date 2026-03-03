package com.demon.streamvault.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.demon.streamvault.data.diagnostics.SyncDiagnosticsStore
import com.demon.streamvault.data.repository.MediaRepository
import android.util.Log
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.IOException

@HiltWorker
class ProviderSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val repository: MediaRepository,
    private val syncTimestampManager: SyncTimestampManager
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val serviceId = inputData.getLong(KEY_SERVICE_ID, -1L)
        val account = if (serviceId > 0L) repository.getServiceById(serviceId) else null
        val providerType = account?.providerType ?: "ALL"
        Log.d("SYNC", "ProviderSyncWorker start: serviceId=$serviceId provider=$providerType")
        return try {
            if (serviceId > 0L) {
                repository.syncService(serviceId)
            } else {
                repository.syncAllEnabled()
            }
            val targetId = if (serviceId > 0L) serviceId else repository.getSelectedService()?.id
            if (targetId != null && targetId > 0L) {
                val counts = repository.getSyncDiagnosticsCounts(targetId)
                SyncDiagnosticsStore.setCounts(applicationContext, counts)
            }
            syncTimestampManager.updateLastSyncTime()
            Log.d("SYNC", "ProviderSyncWorker success: serviceId=$serviceId provider=$providerType")
            Result.success()
        } catch (e: Exception) {
            val message = e.message ?: "Sync failed"
            Log.e("SYNC", "ProviderSyncWorker failed: serviceId=$serviceId provider=$providerType", e)
            val targetId = if (serviceId > 0L) serviceId else repository.getSelectedService()?.id
            if (targetId != null && targetId > 0L) {
                repository.markSyncError(targetId, message)
            }
            val result = if (isTransient(e)) Result.retry() else Result.failure()
            Log.d("SYNC", "ProviderSyncWorker result: serviceId=$serviceId provider=$providerType result=$result")
            result
        }
    }

    companion object {
        const val KEY_SERVICE_ID = "service_id"
    }

    private fun isTransient(e: Exception): Boolean {
        return e is IOException
    }
}
