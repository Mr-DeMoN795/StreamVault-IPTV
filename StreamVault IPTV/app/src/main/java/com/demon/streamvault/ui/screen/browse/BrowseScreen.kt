package com.demon.streamvault.ui.screen.browse

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.LazyPagingItems
import com.demon.streamvault.ui.components.ChannelCard
import com.demon.streamvault.ui.components.GroupChip
import com.demon.streamvault.ui.components.MovieCard
import com.demon.streamvault.ui.components.SeriesCard
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.Category
import com.demon.streamvault.data.model.MediaItemEntity
import com.demon.streamvault.data.model.ServiceStatus
import com.demon.streamvault.ui.viewmodel.IptvViewModel
import com.demon.streamvault.ui.util.adaptiveGridColumns
import com.demon.streamvault.ui.util.isTwoPaneBrowse

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
    navController: NavController,
    viewModel: IptvViewModel = hiltViewModel()
) {
    val requestedTab = navController.previousBackStackEntry?.savedStateHandle?.get<String>("browse_tab")
    val initialTab = when (requestedTab) {
        "live" -> 0
        "series" -> 1
        "movies" -> 2
        else -> 0
    }
    // clear so it doesn't stick
    LaunchedEffect(requestedTab) {
        navController.previousBackStackEntry?.savedStateHandle?.remove<String>("browse_tab")
    }
    var selectedTab by remember { mutableStateOf(initialTab) }
    val tabs = listOf("Live", "Series", "Movies")
    val services by viewModel.services.collectAsState()
    val selectedService by viewModel.selectedService.collectAsState()
    var serviceMenuOpen by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val canPlay = selectedService?.isEnabled == true && selectedService?.status == ServiceStatus.CONNECTED

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Browse") },
                // No back arrow - Browse is a root destination
                actions = {
                    ExposedDropdownMenuBox(
                        expanded = serviceMenuOpen,
                        onExpandedChange = { serviceMenuOpen = it }
                    ) {
                        TextField(
                            value = selectedService?.name ?: "Select Service",
                            onValueChange = {},
                            readOnly = true,
                            modifier = Modifier
                                .menuAnchor()
                                .widthIn(min = 160.dp),
                            leadingIcon = {
                                Icon(Icons.Rounded.Storage, contentDescription = null)
                            },
                            textStyle = MaterialTheme.typography.labelLarge,
                            colors = TextFieldDefaults.colors()
                        )
                        ExposedDropdownMenu(
                            expanded = serviceMenuOpen,
                            onDismissRequest = { serviceMenuOpen = false }
                        ) {
                            services.forEach { service ->
                                DropdownMenuItem(
                                    text = { Text(service.name) },
                                    onClick = {
                                        viewModel.setSelectedService(service.id)
                                        serviceMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                    IconButton(onClick = { navController.navigate("search/all") }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            if (!canPlay && selectedService != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Service not connected",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Connect your IPTV account to play. Cached content may still appear.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            // Tabs
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) }
                    )
                }
            }

            // Content based on selected tab
            when (selectedTab) {
                0 -> LiveTab(navController, viewModel, canPlay, ctx)
                1 -> SeriesTab(navController, viewModel, canPlay, ctx)
                2 -> MoviesTab(navController, viewModel, canPlay, ctx)
            }
        }
    }
}

@Composable
private fun LiveTab(
    navController: NavController,
    viewModel: IptvViewModel,
    canPlay: Boolean,
    ctx: android.content.Context
) {
    val categories by viewModel.getCategories(ContentType.LIVE).collectAsState(initial = emptyList())
    var selectedCategory by remember { mutableStateOf<Long?>(null) }
    val channels = viewModel.getPagedItems(ContentType.LIVE, selectedCategory).collectAsLazyPagingItems()
    val columns = adaptiveGridColumns()
    val twoPane = isTwoPaneBrowse()

    if (twoPane) {
        Row(modifier = Modifier.fillMaxSize()) {
            CategoryListPane(
                title = "Categories",
                categories = categories,
                selectedCategoryId = selectedCategory,
                onSelect = { selectedCategory = it?.id },
                modifier = Modifier.width(260.dp)
            )
            ContentGridPane(
                columns = columns,
                modifier = Modifier.weight(1f)
            ) {
                mediaItems(channels) { channel ->
                    ChannelCard(
                        channel = channel,
                        onClick = {
                            if (canPlay) navController.navigate("live_details?streamId=${channel.uid}&origin=HOME")
                            else android.widget.Toast.makeText(ctx, "Connect to play", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    } else {
        Column {
            CategoryChipsRow(
                categories = categories,
                selectedCategoryId = selectedCategory,
                onSelect = { selectedCategory = it?.id }
            )
            ContentGridPane(columns = columns) {
                mediaItems(channels) { channel ->
                    ChannelCard(
                        channel = channel,
                        onClick = {
                            if (canPlay) navController.navigate("live_details?streamId=${channel.uid}&origin=HOME")
                            else android.widget.Toast.makeText(ctx, "Connect to play", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun SeriesTab(
    navController: NavController,
    viewModel: IptvViewModel,
    canPlay: Boolean,
    ctx: android.content.Context
) {
    val categories by viewModel.getCategories(ContentType.SERIES).collectAsState(initial = emptyList())
    var selectedCategory by remember { mutableStateOf<Long?>(null) }
    val series = viewModel.getPagedItems(ContentType.SERIES, selectedCategory).collectAsLazyPagingItems()
    val columns = adaptiveGridColumns()
    val twoPane = isTwoPaneBrowse()

    if (twoPane) {
        Row(modifier = Modifier.fillMaxSize()) {
            CategoryListPane(
                title = "Categories",
                categories = categories,
                selectedCategoryId = selectedCategory,
                onSelect = { selectedCategory = it?.id },
                modifier = Modifier.width(260.dp)
            )
            ContentGridPane(
                columns = columns,
                modifier = Modifier.weight(1f)
            ) {
                mediaItems(series) { seriesItem ->
                    SeriesCard(
                        series = seriesItem,
                        onClick = {
                            if (canPlay) navController.navigate("series_details/${seriesItem.uid}?origin=HOME")
                            else android.widget.Toast.makeText(ctx, "Connect to play", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        onFavoriteClick = { viewModel.toggleFavorite(seriesItem) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    } else {
        Column {
            CategoryChipsRow(
                categories = categories,
                selectedCategoryId = selectedCategory,
                onSelect = { selectedCategory = it?.id }
            )
            ContentGridPane(columns = columns) {
                mediaItems(series) { seriesItem ->
                    SeriesCard(
                        series = seriesItem,
                        onClick = {
                            if (canPlay) navController.navigate("series_details/${seriesItem.uid}?origin=HOME")
                            else android.widget.Toast.makeText(ctx, "Connect to play", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        onFavoriteClick = { viewModel.toggleFavorite(seriesItem) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun MoviesTab(
    navController: NavController,
    viewModel: IptvViewModel,
    canPlay: Boolean,
    ctx: android.content.Context
) {
    val categories by viewModel.getCategories(ContentType.MOVIE).collectAsState(initial = emptyList())
    var selectedCategory by remember { mutableStateOf<Long?>(null) }
    val movies = viewModel.getPagedItems(ContentType.MOVIE, selectedCategory).collectAsLazyPagingItems()
    val columns = adaptiveGridColumns()
    val twoPane = isTwoPaneBrowse()

    if (twoPane) {
        Row(modifier = Modifier.fillMaxSize()) {
            CategoryListPane(
                title = "Categories",
                categories = categories,
                selectedCategoryId = selectedCategory,
                onSelect = { selectedCategory = it?.id },
                modifier = Modifier.width(260.dp)
            )
            ContentGridPane(
                columns = columns,
                modifier = Modifier.weight(1f)
            ) {
                mediaItems(movies) { movie ->
                    MovieCard(
                        movie = movie,
                        onClick = {
                            if (canPlay) navController.navigate("movie_details/${movie.uid}?origin=HOME")
                            else android.widget.Toast.makeText(ctx, "Connect to play", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        onFavoriteClick = { viewModel.toggleFavorite(movie) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    } else {
        Column {
            CategoryChipsRow(
                categories = categories,
                selectedCategoryId = selectedCategory,
                onSelect = { selectedCategory = it?.id }
            )
            ContentGridPane(columns = columns) {
                mediaItems(movies) { movie ->
                    MovieCard(
                        movie = movie,
                        onClick = {
                            if (canPlay) navController.navigate("movie_details/${movie.uid}?origin=HOME")
                            else android.widget.Toast.makeText(ctx, "Connect to play", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        onFavoriteClick = { viewModel.toggleFavorite(movie) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryChipsRow(
    categories: List<Category>,
    selectedCategoryId: Long?,
    onSelect: (Category?) -> Unit
) {
    if (categories.isEmpty()) return
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    ) {
        item {
            GroupChip(
                groupTitle = "All",
                isSelected = selectedCategoryId == null,
                onClick = { onSelect(null) }
            )
        }
        items(categories, key = { it.id }) { cat ->
            GroupChip(
                groupTitle = cat.name,
                isSelected = selectedCategoryId == cat.id,
                onClick = { onSelect(if (selectedCategoryId == cat.id) null else cat) }
            )
        }
    }
}

@Composable
private fun CategoryListPane(
    title: String,
    categories: List<Category>,
    selectedCategoryId: Long?,
    onSelect: (Category?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxHeight()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp)
        )
        LazyColumn(
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            item(key = "all") {
                NavigationDrawerItem(
                    label = { Text("All") },
                    selected = selectedCategoryId == null,
                    onClick = { onSelect(null) },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
            items(categories, key = { it.id }) { cat ->
                NavigationDrawerItem(
                    label = { Text(cat.name) },
                    selected = selectedCategoryId == cat.id,
                    onClick = { onSelect(if (selectedCategoryId == cat.id) null else cat) },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun ContentGridPane(
    columns: Int,
    modifier: Modifier = Modifier,
    content: androidx.compose.foundation.lazy.grid.LazyGridScope.() -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize(),
        content = content
    )
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.mediaItems(
    items: LazyPagingItems<MediaItemEntity>,
    content: @Composable (MediaItemEntity) -> Unit
) {
    items(items.itemCount) { index ->
        val item = items[index] ?: return@items
        content(item)
    }
}


