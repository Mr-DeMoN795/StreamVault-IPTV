package com.demon.streamvault.data.repository

import com.demon.streamvault.data.model.Episode
import com.demon.streamvault.data.model.Series

/**
 * UI-friendly "Continue Watching" item for a series, derived from episode watch history.
 */
data class SeriesContinueItem(
    val series: Series,
    val episode: Episode?,
    val lastPositionMs: Long,
    val updatedAt: Long
)
