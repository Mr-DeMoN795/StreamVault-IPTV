package com.demon.streamvault.ui.screen.favorites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.paging.compose.collectAsLazyPagingItems
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.ui.components.MovieCard
import com.demon.streamvault.ui.components.SeriesCard
import com.demon.streamvault.ui.util.adaptiveGridColumns
import com.demon.streamvault.ui.viewmodel.FavoritesViewModel
import com.demon.streamvault.ui.viewmodel.IptvViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    navController: NavController,
    viewModel: IptvViewModel = hiltViewModel(),
    favoritesViewModel: FavoritesViewModel = hiltViewModel()
) {
    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf("Series", "Movies")
    val selectedService by viewModel.selectedService.collectAsState(initial = null)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Favorites") },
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
                0 -> SeriesFavoritesTab(navController, favoritesViewModel, selectedService?.id)
                1 -> MoviesFavoritesTab(navController, favoritesViewModel, selectedService?.id)
            }
        }
    }
}

@Composable
private fun SeriesFavoritesTab(
    navController: NavController,
    viewModel: FavoritesViewModel,
    serviceId: Long?
) {
    val favorites = serviceId?.let { viewModel.favoritesPaging(it, listOf(ContentType.SERIES)) }
        ?.collectAsLazyPagingItems()
    val columns = adaptiveGridColumns()

    if (favorites == null || favorites.itemCount == 0) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            Text("No favorite series")
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(favorites.itemCount) { index ->
                val series = favorites[index] ?: return@items
                SeriesCard(
                    series = series,
                    onClick = { navController.navigate("series_details/${series.uid}?origin=FAVORITES") },
                    onFavoriteClick = { viewModel.onHeartClick(series) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun MoviesFavoritesTab(
    navController: NavController,
    viewModel: FavoritesViewModel,
    serviceId: Long?
) {
    val favorites = serviceId?.let { viewModel.favoritesPaging(it, listOf(ContentType.MOVIE)) }
        ?.collectAsLazyPagingItems()
    val columns = adaptiveGridColumns()

    if (favorites == null || favorites.itemCount == 0) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            Text("No favorite movies")
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(favorites.itemCount) { index ->
                val movie = favorites[index] ?: return@items
                MovieCard(
                    movie = movie,
                    onClick = { navController.navigate("movie_details/${movie.uid}?origin=FAVORITES") },
                    onFavoriteClick = { viewModel.onHeartClick(movie) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
