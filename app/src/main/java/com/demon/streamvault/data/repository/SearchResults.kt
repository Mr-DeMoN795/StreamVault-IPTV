package com.demon.streamvault.data.repository

import com.demon.streamvault.data.model.MediaItemEntity

data class SearchResults(
    val live: List<MediaItemEntity> = emptyList(),
    val movies: List<MediaItemEntity> = emptyList(),
    val series: List<MediaItemEntity> = emptyList(),
    val episodes: List<MediaItemEntity> = emptyList()
) {
    val isEmpty: Boolean
        get() = live.isEmpty() && movies.isEmpty() && series.isEmpty() && episodes.isEmpty()
}
