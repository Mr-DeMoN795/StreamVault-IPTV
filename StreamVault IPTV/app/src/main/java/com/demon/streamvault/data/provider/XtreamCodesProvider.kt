package com.demon.streamvault.data.provider

import com.demon.streamvault.data.model.ContentType
import com.demon.streamvault.data.api.asStringList
import com.demon.streamvault.data.api.parseInfo
import com.demon.streamvault.data.model.ServiceAccount
import com.demon.streamvault.data.api.buildXtreamStreamUrl
import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URI

@Singleton
class XtreamCodesProvider @Inject constructor(
    private val client: XtreamCodesClient
) : Provider {
    override val type: String = "XTREAM"

    override val supportsDeltaSync: Boolean = false

    override suspend fun getRemoteVersion(account: ServiceAccount): String? = null

    override suspend fun validateCredentials(account: ServiceAccount): Result<ValidatedAccount> {
        val baseUrl = account.baseUrl ?: return Result.failure(IllegalStateException("Missing base URL"))
        val username = account.username ?: return Result.failure(IllegalStateException("Missing username"))
        val password = account.password ?: return Result.failure(IllegalStateException("Missing password"))
        return client.validateLogin(baseUrl, username, password).map { resp ->
            val user = resp.user_info
            ValidatedAccount(
                displayName = user?.username,
                statusMessage = user?.status ?: user?.message,
                expiresAt = user?.exp_date?.toLongOrNull()?.let { it * 1000L }
            )
        }
    }

    override suspend fun fetchCategories(account: ServiceAccount, type: ContentType): List<ProviderCategory> {
        val baseUrl = account.baseUrl ?: return emptyList()
        val username = account.username ?: return emptyList()
        val password = account.password ?: return emptyList()
        val result = when (type) {
            ContentType.LIVE -> client.getLiveCategories(baseUrl, username, password)
            ContentType.MOVIE -> client.getVodCategories(baseUrl, username, password)
            ContentType.SERIES -> client.getSeriesCategories(baseUrl, username, password)
            ContentType.EPISODE -> return emptyList()
        }
        return result.getOrThrow().mapIndexed { index, c ->
            ProviderCategory(
                externalId = c.category_id ?: "0",
                name = c.category_name ?: "Uncategorized",
                order = index
            )
        }
    }

    override suspend fun fetchItems(
        account: ServiceAccount,
        type: ContentType,
        categoryExternalId: String?
    ): List<ProviderItem> {
        val baseUrl = account.baseUrl ?: return emptyList()
        val username = account.username ?: return emptyList()
        val password = account.password ?: return emptyList()
        return when (type) {
            ContentType.LIVE -> {
                val streams = client.getLiveStreams(baseUrl, username, password, categoryExternalId).getOrThrow()
                streams.map { s ->
                    val url = s.direct_source?.takeIf { it.isNotBlank() }
                        ?: buildXtreamStreamUrl(baseUrl, "live", username, password, s.stream_id, "m3u8")
                    val logo = normalizeArtworkUrl(baseUrl, s.stream_icon)
                    val providerAddedAt = parseProviderAddedAt(s.added)
                    ProviderItem(
                        providerItemId = s.stream_id,
                        type = ContentType.LIVE,
                        title = s.name,
                        categoryExternalId = s.category_id ?: "0",
                        logo = logo,
                        providerAddedAt = providerAddedAt,
                        addedAt = System.currentTimeMillis(),
                        streamUrl = url,
                        streamFormat = "m3u8"
                    )
                }
            }
            ContentType.MOVIE -> {
                val movies = client.getVodStreams(baseUrl, username, password, categoryExternalId).getOrThrow()
                movies.map { m ->
                    val ext = m.container_extension?.takeIf { it.isNotBlank() } ?: "mp4"
                    val url = m.direct_source?.takeIf { it.isNotBlank() }
                        ?: buildXtreamStreamUrl(baseUrl, "movie", username, password, m.stream_id, ext)
                    val poster = normalizeArtworkUrl(baseUrl, m.stream_icon ?: m.cover)
                    val providerAddedAt = parseProviderAddedAt(m.added)
                    ProviderItem(
                        providerItemId = m.stream_id,
                        type = ContentType.MOVIE,
                        title = m.name,
                        categoryExternalId = m.category_id ?: "0",
                        poster = poster,
                        backdrop = m.backdrop_path.asStringList().firstOrNull(),
                        plot = m.plot,
                        cast = m.cast,
                        director = m.director,
                        genre = m.genre,
                        rating = m.rating,
                        releaseDate = m.releaseDate,
                        duration = m.duration,
                        providerAddedAt = providerAddedAt,
                        addedAt = System.currentTimeMillis(),
                        streamUrl = url,
                        streamFormat = ext
                    )
                }
            }
            ContentType.SERIES -> {
                val series = client.getSeries(baseUrl, username, password, categoryExternalId).getOrThrow()
                series.map { s ->
                    val poster = normalizeArtworkUrl(baseUrl, s.cover)
                    val providerAddedAt = parseProviderAddedAt(s.added)
                    ProviderItem(
                        providerItemId = s.series_id.toString(),
                        type = ContentType.SERIES,
                        title = s.name,
                        categoryExternalId = s.category_id ?: "0",
                        poster = poster,
                        backdrop = s.backdrop_path.asStringList().firstOrNull(),
                        plot = s.plot,
                        cast = s.cast,
                        director = s.director,
                        genre = s.genre,
                        rating = s.rating,
                        releaseDate = s.releaseDate,
                        trailer = s.youtube_trailer,
                        episodeRunTime = s.episode_run_time,
                        providerAddedAt = providerAddedAt,
                        addedAt = System.currentTimeMillis()
                    )
                }
            }
            ContentType.EPISODE -> emptyList()
        }
    }

    override suspend fun fetchEpisodes(account: ServiceAccount, seriesProviderItemId: String): List<ProviderItem> {
        val baseUrl = account.baseUrl ?: return emptyList()
        val username = account.username ?: return emptyList()
        val password = account.password ?: return emptyList()
        val info = client.getSeriesInfo(baseUrl, username, password, seriesProviderItemId).getOrThrow()
        val episodes = info?.episodes ?: return emptyList()
        val out = ArrayList<ProviderItem>()
        episodes.forEach { (_, list) ->
            list.forEach { ep ->
                val ext = ep.container_extension.ifBlank { "mp4" }
                val url = ep.direct_source?.takeIf { it.isNotBlank() }
                    ?: buildXtreamStreamUrl(baseUrl, "series", username, password, ep.id, ext)
                out.add(
                    ProviderItem(
                        providerItemId = ep.id,
                        type = ContentType.EPISODE,
                        title = ep.title,
                        categoryExternalId = null,
                        poster = ep.parseInfo()?.movie_image,
                        plot = ep.parseInfo()?.plot,
                        duration = ep.parseInfo()?.duration,
                        season = ep.season,
                        episodeNum = ep.episode_num.toIntOrNull(),
                        parentProviderItemId = seriesProviderItemId,
                        addedAt = ep.added?.toLongOrNull(),
                        streamUrl = url,
                        streamFormat = ext
                    )
                )
            }
        }
        return out
    }

    override suspend fun resolveStream(
        account: ServiceAccount,
        item: ProviderItem
    ): List<ProviderStreamSource> {
        val url = item.streamUrl ?: return emptyList()
        val out = ArrayList<ProviderStreamSource>()
        out.add(
            ProviderStreamSource(
                url = url,
                headers = item.headers,
                userAgent = item.userAgent,
                format = item.streamFormat
            )
        )

        // For LIVE, add alternate HLS/TS sources when possible to allow auto-switching.
        if (item.type == ContentType.LIVE) {
            val baseUrl = account.baseUrl
            val username = account.username
            val password = account.password
            val streamId = item.providerItemId
            if (!baseUrl.isNullOrBlank() && !username.isNullOrBlank() && !password.isNullOrBlank()) {
                val hlsUrl = buildXtreamStreamUrl(baseUrl, "live", username, password, streamId, "m3u8")
                val tsUrl = buildXtreamStreamUrl(baseUrl, "live", username, password, streamId, "ts")
                out.add(
                    ProviderStreamSource(
                        url = hlsUrl,
                        headers = item.headers,
                        userAgent = item.userAgent,
                        format = "m3u8"
                    )
                )
                out.add(
                    ProviderStreamSource(
                        url = tsUrl,
                        headers = item.headers,
                        userAgent = item.userAgent,
                        format = "ts"
                    )
                )
            }
        }

        return out.distinctBy { it.url }
    }

    override suspend fun fetchEpg(
        account: ServiceAccount,
        channelProviderItemIds: List<String>
    ): List<ProviderEpgProgram> {
        val baseUrl = account.baseUrl ?: return emptyList()
        val username = account.username ?: return emptyList()
        val password = account.password ?: return emptyList()
        val out = ArrayList<ProviderEpgProgram>()
        channelProviderItemIds.forEach { id ->
            val streamId = id.toIntOrNull() ?: return@forEach
            val epg = client.getShortEpg(baseUrl, username, password, streamId, limit = 20).getOrThrow()
            val listings = epg?.epg_listings.orEmpty()
            listings.forEach { l ->
                val start = l.start?.toLongOrNull() ?: return@forEach
                val end = l.end?.toLongOrNull() ?: return@forEach
                out.add(
                    ProviderEpgProgram(
                        channelProviderItemId = id,
                        start = start * 1000L,
                        end = end * 1000L,
                        title = l.title ?: "",
                        description = l.description
                    )
                )
            }
        }
        return out
    }

    private fun normalizeArtworkUrl(baseUrl: String, raw: String?): String? {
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

    private fun parseProviderAddedAt(raw: String?): Long? {
        val parsed = raw?.toLongOrNull() ?: return null
        return if (parsed < 1_000_000_000_000L) parsed * 1000L else parsed
    }
}
