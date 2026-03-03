package com.demon.streamvault.data.provider

import com.demon.streamvault.data.model.ContentType

data class ProviderCategory(
    val externalId: String?,
    val name: String,
    val order: Int = 0
)

data class ValidatedAccount(
    val displayName: String? = null,
    val statusMessage: String? = null,
    val expiresAt: Long? = null
)

data class ProviderItem(
    val providerItemId: String,
    val type: ContentType,
    val title: String,
    val categoryExternalId: String?,
    val logo: String? = null,
    val poster: String? = null,
    val backdrop: String? = null,
    val plot: String? = null,
    val cast: String? = null,
    val director: String? = null,
    val genre: String? = null,
    val rating: String? = null,
    val releaseDate: String? = null,
    val duration: String? = null,
    val trailer: String? = null,
    val episodeRunTime: String? = null,
    val season: Int? = null,
    val episodeNum: Int? = null,
    val parentProviderItemId: String? = null,
    val providerAddedAt: Long? = null,
    val addedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val streamUrl: String? = null,
    val streamFormat: String? = null,
    val headers: Map<String, String>? = null,
    val userAgent: String? = null
)

data class ProviderStreamSource(
    val url: String,
    val headers: Map<String, String>? = null,
    val userAgent: String? = null,
    val drmLicenseUrl: String? = null,
    val format: String? = null
)

data class ProviderEpgProgram(
    val channelProviderItemId: String,
    val start: Long,
    val end: Long,
    val title: String,
    val description: String? = null
)
