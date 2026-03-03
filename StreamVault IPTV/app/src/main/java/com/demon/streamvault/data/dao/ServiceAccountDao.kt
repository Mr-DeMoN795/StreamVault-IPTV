package com.demon.streamvault.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.demon.streamvault.data.model.ServiceAccount
import com.demon.streamvault.data.model.ServiceStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface ServiceAccountDao {
    @Query("SELECT * FROM service_accounts ORDER BY name")
    fun observeAll(): Flow<List<ServiceAccount>>

    @Query("SELECT * FROM service_accounts WHERE isEnabled = 1 ORDER BY name")
    fun observeEnabled(): Flow<List<ServiceAccount>>

    @Query("SELECT * FROM service_accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ServiceAccount?

    @Query("SELECT * FROM service_accounts WHERE isEnabled = 1 ORDER BY name LIMIT 1")
    suspend fun getFirstEnabled(): ServiceAccount?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: ServiceAccount): Long

    @Update
    suspend fun update(account: ServiceAccount)

    @Query("DELETE FROM service_accounts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE service_accounts SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE service_accounts SET lastSyncAt = :lastSyncAt, lastError = :lastError WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, lastSyncAt: Long?, lastError: String?)

    @Query("UPDATE service_accounts SET status = :status, lastError = :lastError WHERE id = :id")
    suspend fun updateConnectionStatus(id: Long, status: ServiceStatus, lastError: String?)
}
