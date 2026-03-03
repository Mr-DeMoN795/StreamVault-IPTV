package com.demon.streamvault.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "service_accounts",
    indices = [
        Index(value = ["providerType"]),
        Index(value = ["isEnabled"]),
        Index(value = ["status"])
    ]
)
data class ServiceAccount(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val providerType: String,
    val name: String,
    val baseUrl: String? = null,
    val username: String? = null,
    val password: String? = null,
    val token: String? = null,
    val isEnabled: Boolean = true,
    val status: ServiceStatus = ServiceStatus.DISCONNECTED,
    val lastError: String? = null,
    val lastSyncAt: Long? = null
)

enum class ServiceStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}
