package com.demon.streamvault.data.model

/**
 * Minimal EPG models for Xtream Codes' `get_short_epg` response.
 * Fields are kept nullable because providers vary in what they return.
 */

data class ShortEpgResponse(
    val epg_listings: List<EpgListing> = emptyList()
)

data class EpgListing(
    val title: String? = null,
    val description: String? = null,
    val start: String? = null,
    val end: String? = null,
    val start_timestamp: Long? = null,
    val stop_timestamp: Long? = null
)
