package com.demon.streamvault.data.provider

import com.demon.streamvault.data.api.M3uParser
import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.model.ServiceAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import javax.inject.Inject
import javax.inject.Singleton
import java.net.URI

@Singleton
class M3uProvider @Inject constructor(
    private val httpClient: OkHttpClient
) : Provider {
    override val type: String = "M3U"

    override val supportsDeltaSync: Boolean = false

    override suspend fun getRemoteVersion(account: ServiceAccount): String? = null

    override suspend fun validateCredentials(account: ServiceAccount): Result<ValidatedAccount> {
        val url = account.baseUrl ?: return Result.failure(IllegalStateException("Missing M3U URL"))
        return try {
            val ok = withContext(Dispatchers.IO) {
                val req = Request.Builder().url(url).build()
                httpClient.newCall(req).execute().use { it.isSuccessful }
            }
            if (ok) Result.success(ValidatedAccount(displayName = account.name))
            else Result.failure(Exception("M3U fetch failed"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun fetchCategories(account: ServiceAccount, type: ContentType): List<ProviderCategory> {
        if (type != ContentType.LIVE) return emptyList()
        val url = account.baseUrl ?: return emptyList()
        val entries = fetchEntries(url)
        return entries
            .map { it.group?.takeIf { g -> g.isNotBlank() } ?: "Other" }
            .distinct()
            .mapIndexed { index, name ->
                ProviderCategory(externalId = name, name = name, order = index)
            }
    }

    override suspend fun fetchItems(
        account: ServiceAccount,
        type: ContentType,
        categoryExternalId: String?
    ): List<ProviderItem> {
        if (type != ContentType.LIVE) return emptyList()
        val url = account.baseUrl ?: return emptyList()
        val entries = fetchEntries(url)
        return entries
            .filter { categoryExternalId == null || (it.group ?: "Other") == categoryExternalId }
            .map { e ->
                val normalizedLogo = normalizeLogoUrl(url, e.logo)
                ProviderItem(
                    providerItemId = "${e.name}|${e.url}".hashCode().toString(),
                    type = ContentType.LIVE,
                    title = e.name,
                    categoryExternalId = e.group?.takeIf { g -> g.isNotBlank() } ?: "Other",
                    logo = normalizedLogo,
                    streamUrl = e.url
                )
            }
    }

    override suspend fun fetchEpisodes(
        account: ServiceAccount,
        seriesProviderItemId: String
    ): List<ProviderItem> = emptyList()

    override suspend fun resolveStream(
        account: ServiceAccount,
        item: ProviderItem
    ): List<ProviderStreamSource> {
        val url = item.streamUrl ?: return emptyList()
        return listOf(ProviderStreamSource(url = url, headers = item.headers, userAgent = item.userAgent))
    }

    override suspend fun fetchEpg(
        account: ServiceAccount,
        channelProviderItemIds: List<String>
    ): List<ProviderEpgProgram> = emptyList()

    private suspend fun fetchEntries(url: String) = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("M3U fetch failed: HTTP ${resp.code}")
            }
            val body = resp.body?.string().orEmpty()
            M3uParser.parse(body)
        }
    }

    private fun normalizeLogoUrl(baseUrl: String, raw: String?): String? {
        val value = raw?.trim().takeIf { !it.isNullOrBlank() } ?: return null
        if (value.startsWith("http://", true) || value.startsWith("https://", true)) return value
        if (value.startsWith("//")) {
            val scheme = baseUrl.toHttpUrlOrNull()?.scheme ?: "https"
            return "$scheme:$value"
        }
        return runCatching {
            URI(baseUrl).resolve(value).toString()
        }.getOrDefault(value)
    }
}
