package com.demon.streamvault.ui.util

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration

@Composable
@ReadOnlyComposable
fun isTvMode(): Boolean {
    val config = LocalConfiguration.current
    val uiModeType = config.uiMode and Configuration.UI_MODE_TYPE_MASK
    return uiModeType == Configuration.UI_MODE_TYPE_TELEVISION
}

@Composable
@ReadOnlyComposable
fun isCarMode(): Boolean {
    val config = LocalConfiguration.current
    val uiModeType = config.uiMode and Configuration.UI_MODE_TYPE_MASK
    return uiModeType == Configuration.UI_MODE_TYPE_CAR
}

