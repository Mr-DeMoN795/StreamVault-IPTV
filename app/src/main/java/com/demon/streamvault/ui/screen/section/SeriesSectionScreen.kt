package com.demon.streamvault.ui.screen.section

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.MediaItemEntity
import com.demon.streamvault.data.model.ServiceStatus
import com.demon.streamvault.data.repository.SeriesContinueWatchingItem
import com.demon.streamvault.R
import com.demon.streamvault.ui.components.SeriesCard
import com.demon.streamvault.ui.util.adaptiveGridColumns
import com.demon.streamvault.ui.viewmodel.HistoryViewModel
import com.demon.streamvault.ui.viewmodel.IptvViewModel
import com.demon.streamvault.ui.navigation.safePopToHome
import com.demon.streamvault.ui.util.rememberDebouncedClick
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesSectionScreen(
    navController: NavController,
    viewModel: IptvViewModel = hiltViewModel()
) {
    val historyViewModel: HistoryViewModel = hiltViewModel()
    val stateHandle = navController.currentBackStackEntry?.savedStateHandle
    val initialTab = stateHandle?.get<Int>("series_selected_tab") ?: 0
    val initialCategory = stateHandle?.get<Long>("series_selected_category")

    val categories by viewModel.getCategories(ContentType.SERIES).collectAsState(initial = emptyList())
    var selectedCategory by remember { mutableStateOf<Long?>(initialCategory) }
    val selectedCategoryFlow = remember { MutableStateFlow<Long?>(initialCategory) }
    val series = viewModel.seriesPagingFlow(selectedCategoryFlow).collectAsLazyPagingItems()
    val favorites by viewModel.observeFavoriteItems(ContentType.SERIES).collectAsState(initial = emptyList())
    val selectedService by viewModel.selectedService.collectAsState(initial = null)
    val syncInProgress by viewModel.syncInProgress.collectAsState()
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val columns = adaptiveGridColumns()
    val serviceIdForHistory = selectedService?.id
    val seriesHistoryCount = if (serviceIdForHistory != null) {
        historyViewModel.observeSeriesContinueWatching(serviceIdForHistory)
            .collectAsState(initial = emptyList()).value.size
    } else 0
    val tabs = listOf(
        stringResource(R.string.tab_browse),
        stringResource(R.string.tab_favorites),
        stringResource(R.string.tab_history)
    )
    val pagerState = rememberPagerState(initialPage = initialTab) { tabs.size }
    val scope = rememberCoroutineScope()
    var showSyncDialog by remember { mutableStateOf(false) }
    var syncFinished by remember { mutableStateOf(false) }
    var syncMessage by remember { mutableStateOf<String?>(null) }
    val gridStateKey = Triple(selectedService?.id, selectedCategory, pagerState.currentPage)
    val listStateKey = Pair(selectedService?.id, pagerState.currentPage)
    val gridState = remember(gridStateKey) { LazyGridState() }
    val categoryListState = remember(listStateKey) { LazyListState() }
    LaunchedEffect(pagerState.currentPage) {
        stateHandle?.set("series_selected_tab", pagerState.currentPage)
    }
    LaunchedEffect(selectedCategory, gridState) {
        stateHandle?.set("series_selected_category", selectedCategory)
        selectedCategoryFlow.value = selectedCategory
        gridState.scrollToItem(0)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                series.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                modifier = Modifier.height(64.dp),
                title = { Text(stringResource(R.string.section_series)) },
                navigationIcon = {
                    val onBackClick = rememberDebouncedClick(500L) {
                        safePopToHome(navController)
                    }
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    IconButton(onClick = { navController.navigate("search/series") }) {
                        Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.common_search))
                    }
                    IconButton(
                        onClick = {
                            val canSync = selectedService?.status == ServiceStatus.CONNECTED
                            if (!canSync) {
                                android.widget.Toast.makeText(
                                    ctx,
                                    ctx.getString(R.string.service_not_connected),
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                                return@IconButton
                            }
                            showSyncDialog = true
                            syncFinished = false
                            syncMessage = null
                            viewModel.syncServiceTypeNow(ContentType.SERIES) { result ->
                                if (result.isSuccess) {
                                    series.refresh()
                                }
                                syncMessage = if (result.isSuccess) ctx.getString(R.string.series_refreshed)
                                else ctx.getString(
                                    R.string.refresh_failed,
                                    result.exceptionOrNull()?.message ?: ctx.getString(R.string.common_unknown_error)
                                )
                                syncFinished = true
                            }
                        },
                        enabled = (selectedService?.id?.let { syncInProgress[it] == true } != true) && !showSyncDialog
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.common_refresh))
                    }
                    IconButton(onClick = { navController.navigate("downloads") }) {
                        Icon(Icons.Rounded.Download, contentDescription = stringResource(R.string.downloads_title))
                    }
                    IconButton(onClick = { navController.navigate("settings") }) {
                        Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings_title))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, title ->
                    val selected = pagerState.currentPage == index
                    Surface(
                        onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = if (selected) null else BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                        ),
                        tonalElevation = if (selected) 2.dp else 0.dp
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    0 -> {
                        Row(modifier = Modifier.fillMaxSize()) {
                            CategoryPane(
                                title = stringResource(R.string.categories_title),
                                categories = categories,
                                selectedCategoryId = selectedCategory,
                                onSelect = { selectedCategory = it },
                                modifier = Modifier.width(240.dp),
                                listState = categoryListState
                            )
                            SeriesGrid(
                                navController = navController,
                                series = series,
                                selectedService = selectedService,
                                syncInProgress = syncInProgress,
                                ctx = ctx,
                                columns = columns,
                                viewModel = viewModel,
                                gridState = gridState
                            )
                        }
                    }
                    1 -> {
                        SimpleGrid(
                            items = favorites,
                            columns = columns,
                            onClick = { navController.navigate("series_details/${it.uid}?origin=SERIES") },
                            onFavoriteClick = { viewModel.toggleFavorite(it) }
                        )
                    }
                    2 -> {
                        SeriesHistoryGrid(
                            navController = navController,
                            historyViewModel = historyViewModel,
                            serviceId = selectedService?.id,
                            columns = columns
                        )
                    }
                }
            }
        }
    }

    if (showSyncDialog) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text(stringResource(R.string.sync_series_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!syncFinished) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            Text(stringResource(R.string.syncing_series))
                        }
                    } else {
                        Text(syncMessage ?: stringResource(R.string.sync_complete))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showSyncDialog = false },
                    enabled = syncFinished
                ) { Text(stringResource(R.string.common_ok)) }
            }
        )
    }
}

@Composable
private fun SeriesItemCard(
    item: MediaItemEntity,
    onClick: () -> Unit,
    onFavoriteClick: (() -> Unit)?
) {
    SeriesCard(series = item, onClick = onClick, onFavoriteClick = onFavoriteClick)
}

@Composable
private fun SeriesGrid(
    navController: NavController,
    series: androidx.paging.compose.LazyPagingItems<MediaItemEntity>,
    selectedService: com.demon.streamvault.data.model.ServiceAccount?,
    syncInProgress: Map<Long, Boolean>,
    ctx: android.content.Context,
    columns: Int,
    viewModel: IptvViewModel,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState
) {
    val refreshState = series.loadState.refresh
    val loadError = refreshState as? LoadState.Error
    val isSyncing = selectedService?.id?.let { syncInProgress[it] == true } == true
    val shouldShowEmpty =
        refreshState is LoadState.NotLoading &&
            series.itemCount == 0 &&
            !isSyncing &&
            (selectedService?.lastSyncAt == null || !selectedService?.lastError.isNullOrBlank() || loadError != null)
    var showEmpty by remember { mutableStateOf(false) }
    val lastNonEmptyItems = remember { mutableStateOf<List<MediaItemEntity>>(emptyList()) }
    val snapshot = series.itemSnapshotList.items
    LaunchedEffect(snapshot) {
        if (snapshot.isNotEmpty()) {
            lastNonEmptyItems.value = snapshot
        }
    }
    val renderItems = if (refreshState is LoadState.Loading && snapshot.isEmpty()) {
        lastNonEmptyItems.value
    } else {
        snapshot
    }
    LaunchedEffect(shouldShowEmpty) {
        if (shouldShowEmpty) {
            delay(500)
            showEmpty = shouldShowEmpty
        } else {
            showEmpty = false
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        state = gridState,
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showEmpty && renderItems.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(
                    title = stringResource(R.string.no_content_yet),
                    message = loadError?.error?.message ?: selectedService?.lastError,
                    canSync = selectedService?.status == ServiceStatus.CONNECTED,
                    isSyncing = isSyncing,
                    onSync = {
                        val id = selectedService?.id ?: return@EmptyState
                        viewModel.syncServiceNow(id) { result ->
                            val msg = if (result.isSuccess) ctx.getString(R.string.sync_completed)
                            else ctx.getString(
                                R.string.sync_failed,
                                result.exceptionOrNull()?.message ?: ctx.getString(R.string.common_unknown_error)
                            )
                            android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        } else {
            items(renderItems, key = { it.uid }) { item ->
                SeriesItemCard(
                    item = item,
                    onClick = { navController.navigate("series_details/${item.uid}?origin=SERIES") },
                    onFavoriteClick = { viewModel.toggleFavorite(item) }
                )
            }
        }
    }
}

@Composable
private fun CategoryPane(
    title: String,
    categories: List<com.demon.streamvault.data.model.Category>,
    selectedCategoryId: Long?,
    onSelect: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    listState: androidx.compose.foundation.lazy.LazyListState
) {
    Column(modifier = modifier.fillMaxHeight()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp)
        )
        LazyColumn(
            contentPadding = PaddingValues(bottom = 16.dp),
            state = listState
        ) {
            item(key = "all") {
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.recently_added)) },
                    selected = selectedCategoryId == null,
                    onClick = { onSelect(null) },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
            lazyItems(categories, key = { it.id }) { cat ->
                NavigationDrawerItem(
                    label = { Text(cat.name) },
                    selected = selectedCategoryId == cat.id,
                    onClick = { onSelect(cat.id) },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun SimpleGrid(
    items: List<MediaItemEntity>,
    columns: Int,
    onClick: (MediaItemEntity) -> Unit,
    onFavoriteClick: (MediaItemEntity) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { it.uid }) { item ->
            SeriesItemCard(item = item, onClick = { onClick(item) }, onFavoriteClick = { onFavoriteClick(item) })
        }
    }
}

@Composable
private fun SeriesHistoryGrid(
    navController: NavController,
    historyViewModel: HistoryViewModel,
    serviceId: Long?,
    columns: Int
) {
    val history = if (serviceId != null) {
        historyViewModel.observeSeriesContinueWatching(serviceId).collectAsState(initial = emptyList()).value
    } else {
        emptyList()
    }

    if (history.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(stringResource(R.string.no_watch_history))
        }
        return
    }

    val scope = rememberCoroutineScope()
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(history, key = { "${it.serviceId}_${it.seriesId}" }) { entry ->
            androidx.compose.foundation.layout.Box {
                SeriesCard(
                    series = mapToSeriesCardItem(entry),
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
                    }
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    IconButton(
                        onClick = {
                            val sid = serviceId ?: return@IconButton
                            historyViewModel.removeSeries(sid, entry.seriesId)
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.common_remove),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun mapToSeriesCardItem(entry: SeriesContinueWatchingItem): MediaItemEntity {
    return MediaItemEntity(
        uid = entry.seriesId,
        serviceId = entry.serviceId,
        providerItemId = "series_${entry.seriesId}",
        type = ContentType.SERIES,
        title = entry.seriesTitle ?: "",
        poster = entry.posterUrl
    )
}


@Composable
private fun EmptyState(
    title: String,
    message: String?,
    canSync: Boolean,
    isSyncing: Boolean,
    onSync: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        Text(
            text = message ?: stringResource(R.string.sync_service_to_load),
            style = MaterialTheme.typography.bodyMedium,
            color = if (message != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = onSync, enabled = canSync && !isSyncing) {
            if (isSyncing) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier
                            .width(16.dp)
                            .height(16.dp),
                        strokeWidth = 2.dp
                    )
                    Text(stringResource(R.string.settings_syncing))
                }
            } else {
                Text(stringResource(R.string.settings_sync_now))
            }
        }
    }
}

