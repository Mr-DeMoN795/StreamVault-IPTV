package com.demon.streamvault.ui.screen.diagnostics

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.demon.streamvault.R
import com.demon.streamvault.ui.viewmodel.DiagnosticsViewModel
import com.demon.streamvault.ui.viewmodel.DiagnosticsState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsScreen(
    navController: NavController,
    viewModel: DiagnosticsViewModel = hiltViewModel()
) {
    val diagnostics by viewModel.diagnostics.collectAsState(initial = DiagnosticsState())
    // Note: We intentionally keep this screen independent of other ViewModels.
    // After a restore, any lingering singleton instances can be in a closed/invalid state
    // until the user restarts. Diagnostics should never crash because of that.
    
    LaunchedEffect(Unit) {
        viewModel.refreshDiagnostics()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.diagnostics_title)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            viewModel.refreshDiagnostics()
                        }
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.common_refresh))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // IPTV Connection
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.diagnostics_iptv_connection), style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(stringResource(R.string.diagnostics_status, if (diagnostics.isLoggedIn) stringResource(R.string.status_connected) else stringResource(R.string.status_not_connected)))
                        if (diagnostics.isLoggedIn) {
                            Text(stringResource(R.string.diagnostics_server, diagnostics.serverUrl ?: stringResource(R.string.common_unknown)))
                            Text(stringResource(R.string.diagnostics_username, diagnostics.username?.take(3)?.padEnd(diagnostics.username?.length ?: 0, '*') ?: stringResource(R.string.common_unknown)))
                        }
                    }
                }
            }
            
            // Room Database Counts
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.diagnostics_db_counts), style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(stringResource(R.string.diagnostics_live_channels, diagnostics.liveChannelsCount))
                        Text(stringResource(R.string.diagnostics_movies, diagnostics.moviesCount))
                        Text(stringResource(R.string.diagnostics_series, diagnostics.seriesCount))
                        Text(stringResource(R.string.diagnostics_episodes, diagnostics.episodesCount))
                        Text(stringResource(R.string.diagnostics_categories, diagnostics.categoriesCount))
                    }
                }
            }
            
            // Favorites & History
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.diagnostics_favorites_history), style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(stringResource(R.string.diagnostics_fav_total, diagnostics.favoritesTotalCount))
                        Text(stringResource(R.string.diagnostics_fav_live, diagnostics.favoritesLiveCount))
                        Text(stringResource(R.string.diagnostics_fav_movies, diagnostics.favoritesMoviesCount))
                        Text(stringResource(R.string.diagnostics_fav_series, diagnostics.favoritesSeriesCount))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(stringResource(R.string.diagnostics_history_total, diagnostics.historyTotalCount))
                        Text(stringResource(R.string.diagnostics_history_live, diagnostics.historyLiveCount))
                        Text(stringResource(R.string.diagnostics_history_movies, diagnostics.historyMoviesCount))
                        Text(stringResource(R.string.diagnostics_history_episodes, diagnostics.historyEpisodesCount))
                    }
                }
            }
            
            // Sync Diagnostics (snapshot right after the last sync)
            if (diagnostics.lastSyncCountsTime != null) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.diagnostics_sync), style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(stringResource(R.string.diagnostics_captured_at, diagnostics.lastSyncCountsTime ?: ""))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(stringResource(R.string.diagnostics_live_categories, diagnostics.syncLiveCats ?: 0))
                            Text(stringResource(R.string.diagnostics_live_channels, diagnostics.syncLive ?: 0))
                            Text(stringResource(R.string.diagnostics_vod_categories, diagnostics.syncVodCats ?: 0))
                            Text(stringResource(R.string.diagnostics_movies, diagnostics.syncMovies ?: 0))
                            Text(stringResource(R.string.diagnostics_series_categories, diagnostics.syncSeriesCats ?: 0))
                            Text(stringResource(R.string.diagnostics_series, diagnostics.syncSeries ?: 0))
                            Text(stringResource(R.string.diagnostics_episodes, diagnostics.syncEpisodes ?: 0))
                        }
                    }
                }
            }
            
            // Recent API Errors
            if (diagnostics.recentErrors.isNotEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.diagnostics_recent_api_errors), style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(8.dp))
                            diagnostics.recentErrors.take(5).forEach { error ->
                                Text(
                                    text = "${error.endpoint}: ${error.message} (${error.code})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
            
            // Playback Diagnostics
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.diagnostics_playback), style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(stringResource(R.string.diagnostics_last_url, diagnostics.lastPlaybackUrl ?: stringResource(R.string.common_na)))
                        Text(stringResource(R.string.diagnostics_container_ext, diagnostics.lastPlaybackContainerExt ?: stringResource(R.string.common_na)))
                        Text(
                            stringResource(R.string.diagnostics_last_error, diagnostics.lastPlaybackError ?: stringResource(R.string.common_none)),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (diagnostics.lastPlaybackError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Backup / Restore Diagnostics
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.diagnostics_backup_restore), style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.diagnostics_last_backup_zip_size, (
                                diagnostics.lastBackupZipSizeBytes?.let {
                                    val mb = it.toDouble() / (1024.0 * 1024.0)
                                    String.format(java.util.Locale.getDefault(), "%.2f MB", mb)
                                } ?: stringResource(R.string.common_na)
                            ))
                        )
                        Text(
                            stringResource(R.string.diagnostics_last_restore_result, diagnostics.lastRestoreResult ?: stringResource(R.string.common_na)),
                            style = MaterialTheme.typography.bodySmall,
                            color = if ((diagnostics.lastRestoreResult ?: "").startsWith("Error", ignoreCase = true))
                                MaterialTheme.colorScheme.error
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}


