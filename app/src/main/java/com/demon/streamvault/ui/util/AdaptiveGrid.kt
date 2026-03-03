package com.demon.streamvault.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration

@Composable
@ReadOnlyComposable
fun adaptiveGridColumns(): Int {
    val width = LocalConfiguration.current.screenWidthDp
    return when {
        isTvMode() -> when {
            width < 900 -> 4
            width < 1200 -> 6
            width < 1600 -> 7
            else -> 8
        }
        width < 600 -> 2
        width < 700 -> 3
        width < 840 -> 4
        width < 1000 -> 5
        else -> 6
    }
}

@Composable
@ReadOnlyComposable
fun isTwoPaneBrowse(): Boolean {
    val config = LocalConfiguration.current
    val width = config.screenWidthDp
    val isLandscape = config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    // Two-pane for large screens or landscape tablets/phones
    return isTvMode() || width >= 840 || (isLandscape && width >= 600)
}
