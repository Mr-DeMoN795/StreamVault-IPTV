package com.demon.streamvault.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavController
import com.demon.streamvault.ui.util.isTvMode
import com.demon.streamvault.ui.util.tvFocusRing

@Composable
fun TopCornerActions(
    navController: NavController,
    modifier: Modifier = Modifier,
    iconTint: Color = MaterialTheme.colorScheme.onBackground,
    onDownloadClick: () -> Unit,
    onSettingsClick: (() -> Unit)? = null
) {
    val isTv = isTvMode()
    Row(modifier = modifier) {
        IconButton(
            onClick = onDownloadClick,
            modifier = if (isTv) Modifier.tvFocusRing() else Modifier
        ) {
            Icon(Icons.Rounded.Download, contentDescription = "Download", tint = iconTint)
        }
        // Settings: open Settings screen directly
    IconButton(
        onClick = { onSettingsClick?.invoke() ?: navController.navigate("settings") },
        modifier = if (isTv) Modifier.tvFocusRing() else Modifier
    ) {
            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = iconTint)
        }
    }
}


