package com.demon.streamvault.ui.util

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

@Composable
fun rememberDebouncedClick(
    intervalMs: Long = 500L,
    onClick: () -> Unit
): () -> Unit {
    val lastClickAt = remember { mutableStateOf(0L) }
    return debounced@{
        val now = SystemClock.elapsedRealtime()
        if (now - lastClickAt.value < intervalMs) return@debounced
        lastClickAt.value = now
        onClick()
    }
}
