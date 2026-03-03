package com.demon.streamvault.ui.screen.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.demon.streamvault.R
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.MediaItemEntity
import com.demon.streamvault.ui.components.ChannelCard
import com.demon.streamvault.ui.components.MovieCard
import com.demon.streamvault.ui.components.SeriesCard
import com.demon.streamvault.ui.viewmodel.IptvViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    navController: NavController,
    scope: String = "all",
    initialQuery: String = "",
    viewModel: IptvViewModel = hiltViewModel()
) {
    val normalizedScope = remember(scope) { scope.lowercase(Locale.ROOT).trim() }
    val type = when (normalizedScope) {
        "live" -> ContentType.LIVE
        "movies" -> ContentType.MOVIE
        "series" -> ContentType.SERIES
        "episodes" -> ContentType.EPISODE
        else -> null
    }

    val stateHandle = navController.currentBackStackEntry?.savedStateHandle
    var query by rememberSaveable {
        mutableStateOf(stateHandle?.get<String>("search_query") ?: initialQuery)
    }
    LaunchedEffect(initialQuery) {
        if (query.isBlank() && initialQuery.isNotBlank()) {
            query = initialQuery
        }
    }
    val selectedService by viewModel.selectedService.collectAsState(initial = null)
    val canSearch = query.trim().isNotEmpty()
    val scopedResults = if (canSearch && type != null && normalizedScope != "all") {
        viewModel.observeSearchByType(type, query).collectAsState(initial = emptyList()).value
    } else {
        emptyList()
    }
    val title = when (normalizedScope) {
        "live" -> stringResource(R.string.search_live_title)
        "movies" -> stringResource(R.string.search_movies_title)
        "series" -> stringResource(R.string.search_series_title)
        "episodes" -> stringResource(R.string.search_episodes_title)
        else -> stringResource(R.string.search_title)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { navController.popBackStack() }) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
            }
            Text(text = title, style = MaterialTheme.typography.titleMedium)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    stateHandle?.set("search_query", it)
                },
                placeholder = { Text(stringResource(R.string.search_placeholder)) },
                textStyle = MaterialTheme.typography.bodyLarge,
                singleLine = true,
                maxLines = 1,
                minLines = 1,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                trailingIcon = {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            )
        }

        if (!canSearch) {
            return@Column
        }

        if (normalizedScope == "all") {
            val resultsByType = viewModel.observeSearchResults(query).collectAsState(
                initial = com.demon.streamvault.data.repository.SearchResults()
            ).value
            if (resultsByType.isEmpty) {
                Text(
                    text = stringResource(R.string.search_no_results, query),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }
            SearchResultsSections(
                state = resultsByType,
                onItemClick = { item ->
                    when (item.type) {
                        ContentType.LIVE -> navController.navigate("live_details?streamId=${item.uid}&origin=HOME")
                        ContentType.MOVIE -> navController.navigate("movie_details/${item.uid}?origin=HOME")
                        ContentType.SERIES -> navController.navigate("series_details/${item.uid}?origin=HOME")
                        ContentType.EPISODE -> navController.navigate("series_details/${item.parentItemId ?: item.uid}?origin=HOME")
                    }
                }
            )
        } else {
            if (scopedResults.isEmpty()) {
                Text(
                    text = stringResource(R.string.search_no_results, query),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }
            SearchResultsGrid(
                items = scopedResults,
                onItemClick = { item ->
                    when (item.type) {
                        ContentType.LIVE -> navController.navigate("live_details?streamId=${item.uid}&origin=HOME")
                        ContentType.MOVIE -> navController.navigate("movie_details/${item.uid}?origin=HOME")
                        ContentType.SERIES -> navController.navigate("series_details/${item.uid}?origin=HOME")
                        ContentType.EPISODE -> navController.navigate("series_details/${item.parentItemId ?: item.uid}?origin=HOME")
                    }
                }
            )
        }
    }
}

@Composable
private fun SearchResultsSections(
    state: com.demon.streamvault.data.repository.SearchResults,
    onItemClick: (MediaItemEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (state.live.isNotEmpty()) {
            item {
                SectionHeader(title = stringResource(R.string.section_live))
            }
            lazyItems(state.live, key = { it.uid }) { item ->
                SearchResultRow(item = item, onClick = { onItemClick(item) })
            }
        }
        if (state.movies.isNotEmpty()) {
            item {
                SectionHeader(title = stringResource(R.string.section_movies))
            }
            lazyItems(state.movies, key = { it.uid }) { item ->
                SearchResultRow(item = item, onClick = { onItemClick(item) })
            }
        }
        if (state.series.isNotEmpty()) {
            item {
                SectionHeader(title = stringResource(R.string.section_series))
            }
            lazyItems(state.series, key = { it.uid }) { item ->
                SearchResultRow(item = item, onClick = { onItemClick(item) })
            }
        }
        if (state.episodes.isNotEmpty()) {
            item {
                SectionHeader(title = stringResource(R.string.section_episodes))
            }
            lazyItems(state.episodes, key = { it.uid }) { item ->
                SearchResultRow(item = item, onClick = { onItemClick(item) })
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String
) {
    Text(text = title, style = MaterialTheme.typography.titleSmall)
}

@Composable
private fun SearchResultRow(
    item: MediaItemEntity,
    onClick: () -> Unit
) {
    androidx.compose.material3.Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = item.title, style = MaterialTheme.typography.titleMedium)
            when (item.type) {
                ContentType.EPISODE -> {
                    val season = item.season ?: 0
                    val episode = item.episodeNum ?: 0
                    Text(
                        text = stringResource(R.string.search_episode_format, season, episode),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun SearchResultsGrid(
    items: List<MediaItemEntity>,
    onItemClick: (MediaItemEntity) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(items, key = { it.uid }) { item ->
            when (item.type) {
                ContentType.LIVE -> ChannelCard(channel = item, onClick = { onItemClick(item) })
                ContentType.MOVIE -> MovieCard(movie = item, onClick = { onItemClick(item) })
                ContentType.SERIES -> SeriesCard(series = item, onClick = { onItemClick(item) })
                ContentType.EPISODE -> SeriesCard(series = item, onClick = { onItemClick(item) })
            }
        }
    }
}
