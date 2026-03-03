package com.demon.streamvault.ui.screen.section

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.paging.PagingData
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.snapshotFlow
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.MediaItemEntity
import com.demon.streamvault.data.model.ServiceStatus
import com.demon.streamvault.R
import com.demon.streamvault.ui.components.ChannelCard
import com.demon.streamvault.ui.util.adaptiveGridColumns
import com.demon.streamvault.ui.viewmodel.IptvViewModel
import com.demon.streamvault.ui.navigation.safePopToHome
import com.demon.streamvault.ui.util.rememberDebouncedClick
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.flowOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveSectionScreen(
    navController: NavController,
    viewModel: IptvViewModel = hiltViewModel()
) {
    val categories by viewModel.getCategories(ContentType.LIVE).collectAsState(initial = emptyList())
    val favorites by viewModel.observeFavoriteItems(ContentType.LIVE).collectAsState(initial = emptyList())
    val history by viewModel.observeWatchHistory(ContentType.LIVE).collectAsState(initial = emptyList())
    val selectedService by viewModel.selectedService.collectAsState(initial = null)
    val syncInProgress by viewModel.syncInProgress.collectAsState()
    val ctx = LocalContext.current
    val tabs = listOf(
        stringResource(R.string.tab_browse),
        stringResource(R.string.tab_favorites),
        stringResource(R.string.tab_history)
    )
    val pagerState = rememberPagerState(initialPage = 0) { tabs.size }
    val scope = rememberCoroutineScope()
    val stateHandle = navController.currentBackStackEntry?.savedStateHandle
    val initialCategory = stateHandle?.get<Long>("live_selected_category")
    var selectedCategory by remember { mutableStateOf<Long?>(initialCategory) }
    val channels = (if (selectedCategory == null) {
        flowOf(PagingData.empty())
    } else {
        viewModel.getPagedItems(ContentType.LIVE, selectedCategory)
    }).collectAsLazyPagingItems()
    val columns = adaptiveGridColumns()
    val canPlay = selectedService?.isEnabled == true && selectedService?.status == ServiceStatus.CONNECTED
    var showSyncDialog by remember { mutableStateOf(false) }
    var syncFinished by remember { mutableStateOf(false) }
    var syncMessage by remember { mutableStateOf<String?>(null) }
    val categoryListState = rememberLazyListState(
        initialFirstVisibleItemIndex = stateHandle?.get<Int>("live_cat_index") ?: 0,
        initialFirstVisibleItemScrollOffset = stateHandle?.get<Int>("live_cat_offset") ?: 0
    )
    val gridStateKey = Pair(selectedService?.id, selectedCategory)
    val gridState = remember(gridStateKey) { LazyGridState() }

    LaunchedEffect(categoryListState) {
        snapshotFlow { categoryListState.firstVisibleItemIndex to categoryListState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .collectLatest { (index, offset) ->
                stateHandle?.set("live_cat_index", index)
                stateHandle?.set("live_cat_offset", offset)
            }
    }
    LaunchedEffect(selectedCategory, gridState) {
        stateHandle?.set("live_selected_category", selectedCategory)
        gridState.scrollToItem(0)
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                modifier = Modifier.height(64.dp),
                title = { Text(stringResource(R.string.section_live)) },
                navigationIcon = {
                    val onBackClick = rememberDebouncedClick(500L) {
                        safePopToHome(navController)
                    }
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    IconButton(onClick = { navController.navigate("search/live") }) {
                        Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.common_search))
                    }
                    IconButton(
                        onClick = {
                            val canSync = selectedService?.status == ServiceStatus.CONNECTED
                            if (!canSync) {
                                Toast.makeText(ctx, ctx.getString(R.string.service_not_connected), Toast.LENGTH_SHORT).show()
                                return@IconButton
                            }
                            showSyncDialog = true
                            syncFinished = false
                            syncMessage = null
                            viewModel.syncServiceTypeNow(ContentType.LIVE) { result ->
                                syncMessage = if (result.isSuccess) ctx.getString(R.string.live_refreshed)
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
            if (!canPlay && selectedService != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = stringResource(R.string.service_not_connected),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = stringResource(R.string.connect_iptv_to_play),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, title ->
                    val selected = pagerState.currentPage == index
                    androidx.compose.material3.Surface(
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
                            LiveGrid(
                                navController = navController,
                                channels = channels,
                                selectedCategoryId = selectedCategory,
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
                    SimpleList(
                        items = favorites,
                        emptyTitle = stringResource(R.string.no_favorites_yet),
                        emptyMessage = stringResource(R.string.live_favorites_empty_message),
                        showRemove = false,
                        onClick = { navController.navigate("live_details?streamId=${it.uid}&origin=HOME") }
                    )
                }
                2 -> {
                    SimpleList(
                        items = history,
                        emptyTitle = stringResource(R.string.no_watch_history),
                        emptyMessage = stringResource(R.string.live_history_empty_message),
                        showRemove = true,
                        onRemove = { viewModel.removeFromHistory(it) },
                        onClick = { navController.navigate("live_details?streamId=${it.uid}&origin=HOME") }
                    )
                }
            }
        }
    }
    }

    if (showSyncDialog) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text(stringResource(R.string.sync_live_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!syncFinished) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            Text(stringResource(R.string.syncing_live))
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
private fun CategoryPane(
    title: String,
    categories: List<com.demon.streamvault.data.model.Category>,
    selectedCategoryId: Long?,
    onSelect: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState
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
            items(categories, key = { it.id }) { cat ->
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
private fun LiveGrid(
    navController: NavController,
    channels: androidx.paging.compose.LazyPagingItems<MediaItemEntity>,
    selectedCategoryId: Long?,
    selectedService: com.demon.streamvault.data.model.ServiceAccount?,
    syncInProgress: Map<Long, Boolean>,
    ctx: android.content.Context,
    columns: Int,
    viewModel: IptvViewModel,
    gridState: LazyGridState
) {
    val refreshState = channels.loadState.refresh
    val loadError = refreshState as? LoadState.Error
    val isSyncing = selectedService?.id?.let { syncInProgress[it] == true } == true
    val shouldShowEmpty =
        refreshState is LoadState.NotLoading &&
            channels.itemCount == 0 &&
            !isSyncing &&
            (selectedService?.lastSyncAt == null || !selectedService?.lastError.isNullOrBlank() || loadError != null)
    var showEmpty by remember { mutableStateOf(false) }
    val lastNonEmptyItems = remember { mutableStateOf<List<MediaItemEntity>>(emptyList()) }
    val snapshot = channels.itemSnapshotList.items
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
    val canPlay = selectedService?.status == ServiceStatus.CONNECTED && selectedService.isEnabled
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        state = gridState,
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (selectedCategoryId == null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = stringResource(R.string.pick_a_category), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(R.string.select_category_left),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (showEmpty && renderItems.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(
                    title = stringResource(R.string.no_live_channels_yet),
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
                            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        } else {
            items(renderItems, key = { it.uid }) { channel ->
                ChannelCard(
                    channel = channel,
                    onClick = {
                        if (canPlay) navController.navigate("live_details?streamId=${channel.uid}&origin=HOME")
                        else Toast.makeText(ctx, ctx.getString(R.string.connect_to_play), Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SimpleList(
    items: List<MediaItemEntity>,
    emptyTitle: String,
    emptyMessage: String,
    showRemove: Boolean,
    onRemove: (MediaItemEntity) -> Unit = {},
    onClick: (MediaItemEntity) -> Unit
) {
    if (items.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = emptyTitle, style = MaterialTheme.typography.titleMedium)
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items, key = { it.uid }) { item ->
            androidx.compose.material3.Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClick(item) },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (showRemove) {
                        IconButton(
                            onClick = { onRemove(item) },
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
                    CircularProgressIndicator(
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
