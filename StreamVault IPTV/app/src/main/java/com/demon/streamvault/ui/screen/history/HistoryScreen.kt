package com.demon.streamvault.ui.screen.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.paging.compose.collectAsLazyPagingItems
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.repository.SeriesContinueWatchingItem
import com.demon.streamvault.ui.components.MovieCard
import com.demon.streamvault.ui.util.adaptiveGridColumns
import com.demon.streamvault.ui.viewmodel.HistoryViewModel
import com.demon.streamvault.ui.viewmodel.IptvViewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    navController: NavController,
    viewModel: IptvViewModel = hiltViewModel(),
    historyViewModel: HistoryViewModel = hiltViewModel()
) {
    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf("Movies", "Series")
    val selectedService by viewModel.selectedService.collectAsState(initial = null)
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("History") },
                actions = {
                    IconButton(onClick = { navController.navigate("search/all") }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) }
                    )
                }
            }

            when (selectedTab) {
                0 -> MoviesHistoryTab(navController, viewModel, historyViewModel, selectedService?.id)
                1 -> SeriesHistoryTab(navController, historyViewModel, selectedService?.id)
            }
        }
    }
}

@Composable
private fun MoviesHistoryTab(
    navController: NavController,
    iptvViewModel: IptvViewModel,
    viewModel: HistoryViewModel,
    serviceId: Long?
) {
    val history = serviceId?.let { viewModel.historyPaging(it, listOf(ContentType.MOVIE)) }
        ?.collectAsLazyPagingItems()
    val columns = adaptiveGridColumns()

    if (history == null || history.itemCount == 0) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            Text("No watch history")
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(history.itemCount) { index ->
                val movie = history[index] ?: return@items
                MovieCard(
                    movie = movie,
                    onClick = {
                        val start = movie.playbackPosition.takeIf { it > 0L }
                        val route = if (start != null) {
                            "player/${movie.uid}?origin=HISTORY&startPositionMs=$start"
                        } else {
                            "player/${movie.uid}?origin=HISTORY"
                        }
                        navController.navigate(route)
                    },
                    onFavoriteClick = { iptvViewModel.toggleFavorite(movie) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SeriesHistoryTab(
    navController: NavController,
    historyViewModel: HistoryViewModel,
    serviceId: Long?
) {
    val scope = rememberCoroutineScope()
    val columns = adaptiveGridColumns()
    val history = if (serviceId != null) {
        historyViewModel.observeSeriesContinueWatching(serviceId).collectAsState(initial = emptyList()).value
    } else {
        emptyList()
    }

    if (history.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            Text("No watch history")
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(history, key = { "${it.serviceId}_${it.seriesId}" }) { entry ->
                SeriesContinueCard(
                    entry = entry,
                    onClick = {
                        scope.launch {
                            val sid = serviceId ?: return@launch
                            val target = historyViewModel.resolveSeriesPlaybackTarget(sid, entry.seriesId)
                            if (target != null) {
                                navController.navigate(
                                    "player/${target.episodeId}?origin=HISTORY&startPositionMs=${target.startPositionMs}"
                                )
                            } else {
                                navController.navigate("series_details/${entry.seriesId}?origin=HISTORY")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SeriesContinueCard(
    entry: SeriesContinueWatchingItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.elevatedCardColors()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!entry.posterUrl.isNullOrBlank()) {
                AsyncImage(
                    model = entry.posterUrl,
                    contentDescription = entry.seriesTitle ?: "Series",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                )
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Text(text = entry.seriesTitle ?: "Series")
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = buildSeriesSubtitle(entry),
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun buildSeriesSubtitle(entry: SeriesContinueWatchingItem): String {
    val season = entry.seasonNumber ?: 0
    val episode = entry.episodeNumber ?: 0
    val remaining = formatMillis(entry.remainingMs)
    return "S${season}E${episode} \u2022 $remaining remaining"
}

private fun formatMillis(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}
