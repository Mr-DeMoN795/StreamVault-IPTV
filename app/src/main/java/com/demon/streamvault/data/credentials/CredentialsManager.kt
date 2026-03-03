package com.demon.streamvault.data.credentials

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.demon.streamvault.data.api.UrlNormalizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages IPTV account credentials using EncryptedSharedPreferences.
 * Note: This uses EncryptedSharedPreferences (not Encrypted DataStore) for credentials.
 * Regular DataStore is used for app settings.
 */
@Singleton
class CredentialsManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val sharedPreferences: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "encrypted_credentials",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    private val _isLoggedIn = MutableStateFlow(hasCredentials())
    val isLoggedIn: Flow<Boolean> = _isLoggedIn.asStateFlow()

    fun saveCredentials(serverUrl: String, username: String, password: String) {
        // Normalize URL before saving (add protocol if missing, ensure proper format)
        val normalizedUrl = UrlNormalizer.normalizeBaseUrl(serverUrl)
        
        sharedPreferences.edit()
            .putString("server_url", normalizedUrl)
            .putString("username", username)
            .putString("password", password)
            .apply()
        _isLoggedIn.value = true
    }

    fun clearCredentials() {
        sharedPreferences.edit().clear().apply()
        _isLoggedIn.value = false
    }

    fun getServerUrl(): String? {
        return sharedPreferences.getString("server_url", null)
    }

    fun getCredentials(): Credentials? {
        val url = sharedPreferences.getString("server_url", null)
        val user = sharedPreferences.getString("username", null)
        val pass = sharedPreferences.getString("password", null)
        
        return if (url != null && user != null && pass != null) {
            Credentials(url, user, pass)
        } else {
            null
        }
    }

    private fun hasCredentials(): Boolean {
        return sharedPreferences.getString("server_url", null) != null &&
               sharedPreferences.getString("username", null) != null &&
               sharedPreferences.getString("password", null) != null
    }
}

data class Credentials(
    val serverUrl: String,
    val username: String,
    val password: String
)
