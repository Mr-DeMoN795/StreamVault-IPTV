package com.demon.streamvault.data.model

sealed class LatestFeedItem {
    abstract val added: Long
    abstract val id: String
    
    data class MovieItem(val movie: Movie, override val added: Long) : LatestFeedItem() {
        override val id: String = movie.streamId
    }
    
    data class SeriesItem(val series: Series, override val added: Long) : LatestFeedItem() {
        override val id: String = series.seriesId
    }
    
    data class EpisodeItem(val episode: Episode, override val added: Long) : LatestFeedItem() {
        override val id: String = episode.episodeId
    }
}
