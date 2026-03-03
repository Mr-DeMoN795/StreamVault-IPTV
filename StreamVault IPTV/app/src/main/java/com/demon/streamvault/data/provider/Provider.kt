package com.demon.streamvault.data.provider

import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.ServiceAccount

interface Provider {
    val type: String

    suspend fun validateCredentials(account: ServiceAccount): Result<ValidatedAccount>

    suspend fun fetchCategories(account: ServiceAccount, type: ContentType): List<ProviderCategory>

    suspend fun fetchItems(
        account: ServiceAccount,
        type: ContentType,
        categoryExternalId: String? = null
    ): List<ProviderItem>

    suspend fun fetchEpisodes(
        account: ServiceAccount,
        seriesProviderItemId: String
    ): List<ProviderItem>

    suspend fun resolveStream(
        account: ServiceAccount,
        item: ProviderItem
    ): List<ProviderStreamSource>

    suspend fun fetchEpg(
        account: ServiceAccount,
        channelProviderItemIds: List<String>
    ): List<ProviderEpgProgram>

    val supportsDeltaSync: Boolean

    suspend fun getRemoteVersion(account: ServiceAccount): String?
}
