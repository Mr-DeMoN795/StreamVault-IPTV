package com.demon.streamvault.data.api

import android.util.Log
import okhttp3.Interceptor
import okhttp3.Response
import java.util.concurrent.ConcurrentLinkedQueue
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApiErrorTracker @Inject constructor() {
    private val recentErrors = ConcurrentLinkedQueue<ApiError>()
    private val MAX_ERRORS = 10
    
    fun trackError(endpoint: String, message: String, code: Int) {
        synchronized(recentErrors) {
            recentErrors.offer(ApiError(endpoint, message, code))
            while (recentErrors.size > MAX_ERRORS) {
                recentErrors.poll()
            }
        }
        Log.e("API_ERROR", "$endpoint: $message ($code)")
    }
    
    fun getRecentErrors(limit: Int = 5): List<ApiError> {
        synchronized(recentErrors) {
            val list = recentErrors.toList()
            return list.takeLast(limit).reversed()
        }
    }
    
    fun clearErrors() {
        synchronized(recentErrors) {
            recentErrors.clear()
        }
    }
}

data class ApiError(
    val endpoint: String,
    val message: String,
    val code: Int
)
