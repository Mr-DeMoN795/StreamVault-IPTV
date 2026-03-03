package com.demon.streamvault.ui.screen.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.demon.streamvault.R
import com.demon.streamvault.data.download.DownloadItem
import com.demon.streamvault.data.download.DownloadStatus
import com.demon.streamvault.ui.viewmodel.IptvViewModel
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

@Composable
fun DownloadsScreen(
    navController: NavController,
    viewModel: IptvViewModel = hiltViewModel(),
    pickDir: Boolean = false
) {
    val items by viewModel.downloads.collectAsState()
    val ctx = LocalContext.current
    val currentDir = remember { mutableStateOf(viewModel.getDownloadDirectoryUri()) }
    val pickDirLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, flags) }
            viewModel.setDownloadDirectoryUri(uri)
            currentDir.value = uri
            Toast.makeText(ctx, ctx.getString(R.string.download_folder_saved), Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(pickDir) {
        if (pickDir) {
            pickDirLauncher.launch(null)
        }
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                    Text(
                        text = stringResource(R.string.downloads_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                IconButton(
                    onClick = { pickDirLauncher.launch(null) }
                ) {
                    Icon(Icons.Rounded.Folder, contentDescription = stringResource(R.string.download_pick_folder))
                }
            }
        }
    ) { padding ->
        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.download_no_downloads))
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                items(items, key = { it.id }) { item ->
                    DownloadRow(
                        item = item,
                        onOpen = {
                            val uri = viewModel.getDownloadUri(item.id)
                            if (uri == null) {
                                Toast.makeText(ctx, ctx.getString(R.string.download_file_not_ready), Toast.LENGTH_SHORT).show()
                                return@DownloadRow
                            }
                            val safeUri = if (uri.scheme == "file") {
                                val rawPath = uri.path ?: uri.toString().removePrefix("file://")
                                var file = File(rawPath)
                                if (!file.exists()) {
                                    val decoded = Uri.decode(rawPath)
                                    file = File(decoded)
                                }
                                if (!file.exists()) {
                                    Toast.makeText(ctx, ctx.getString(R.string.download_file_not_found), Toast.LENGTH_SHORT).show()
                                    return@DownloadRow
                                }
                                FileProvider.getUriForFile(
                                    ctx,
                                    "${ctx.packageName}.fileprovider",
                                    file
                                )
                            } else {
                                uri
                            }
                            val mime = ctx.contentResolver.getType(safeUri)
                                ?: guessMimeFromFilename(item.fileName)
                                ?: "video/*"
                            var intent = Intent(Intent.ACTION_VIEW)
                                .setDataAndType(safeUri, mime)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            var resolved = intent.resolveActivity(ctx.packageManager)
                            if (resolved == null && mime != "video/*") {
                                intent = Intent(Intent.ACTION_VIEW)
                                    .setDataAndType(safeUri, "video/*")
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                resolved = intent.resolveActivity(ctx.packageManager)
                            }
                            if (resolved == null) {
                                intent = Intent(Intent.ACTION_VIEW)
                                    .setDataAndType(safeUri, "*/*")
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                resolved = intent.resolveActivity(ctx.packageManager)
                            }
                            if (resolved != null) {
                                val chooser = Intent.createChooser(intent, "Open with")
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                try {
                                    ctx.startActivity(chooser)
                                } catch (_: Exception) {
                                    Toast.makeText(ctx, ctx.getString(R.string.download_no_app_to_open), Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(ctx, ctx.getString(R.string.download_no_app_to_open), Toast.LENGTH_SHORT).show()
                            }
                        }
                        ,
                        onRetry = {
                            val ok = viewModel.retryDownload(item.id)
                            val msg = if (ok) ctx.getString(R.string.download_retry_started) else ctx.getString(R.string.download_retry_failed)
                            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                        },
                        onCancel = {
                            val ok = viewModel.cancelDownload(item.id)
                            val msg = if (ok) ctx.getString(R.string.download_canceled) else ctx.getString(R.string.download_cancel_failed)
                            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadRow(
    item: DownloadItem,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusPill(status = item.status)
            Text(
                text = formatSizeOnly(item),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (item.status == DownloadStatus.COMPLETED) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.common_open),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(vertical = 2.dp)
                    .clickable { onOpen() }
            )
        } else {
            Spacer(Modifier.height(8.dp))
            val progress = if (item.totalBytes > 0L) {
                item.downloadedBytes.toFloat() / item.totalBytes.toFloat()
            } else {
                -1f
            }
            if (progress in 0f..1f) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.status == DownloadStatus.FAILED) {
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.download_retry)) }
                }
                if (item.status == DownloadStatus.STOPPED) {
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.download_resume)) }
                }
                TextButton(onClick = onCancel) { Text(stringResource(R.string.common_cancel)) }
            }
        }
    }
}

@Composable
private fun StatusPill(status: DownloadStatus) {
    val (label, container, content) = when (status) {
        DownloadStatus.RUNNING -> Triple(stringResource(R.string.download_status_downloading), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        DownloadStatus.QUEUED -> Triple(stringResource(R.string.download_status_queued), MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        DownloadStatus.STOPPED -> Triple(stringResource(R.string.download_status_stopped), MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        DownloadStatus.FAILED -> Triple(stringResource(R.string.download_status_failed), MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
        DownloadStatus.COMPLETED -> Triple(stringResource(R.string.download_status_completed), MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
    }
    Surface(
        color = container,
        contentColor = content,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private fun formatSizeOnly(item: DownloadItem): String {
    val total = item.totalBytes
    val soFar = item.downloadedBytes
    return if (total > 0) {
        "${formatBytes(soFar)} / ${formatBytes(total)}"
    } else {
        formatBytes(soFar)
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var idx = 0
    while (value >= 1024 && idx < units.lastIndex) {
        value /= 1024
        idx++
    }
    return String.format("%.1f %s", value, units[idx])
}

private fun guessMimeFromFilename(name: String?): String? {
    if (name.isNullOrBlank()) return null
    val ext = name
        .substringAfterLast('.', "")
        .lowercase(Locale.ROOT)
        .takeIf { it.isNotBlank() }
        ?: return null
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
}


