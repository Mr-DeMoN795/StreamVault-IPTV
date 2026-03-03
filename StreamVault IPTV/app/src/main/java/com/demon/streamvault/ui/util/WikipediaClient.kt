package com.demon.streamvault.ui.util

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder

/**
 * Wikipedia/MediaWiki client (no API key).
 *
 * Why not only REST /page/summary?
 * - The REST summary endpoint often omits thumbnails for actors.
 * - The MediaWiki API with pageimages + redirects returns thumbnails much more reliably.
 */
object WikipediaClient {
    private const val TAG = "Wiki"

    private val gson = Gson()
    private val http = OkHttpClient()

    // Limit concurrent lookups so we don't trigger rate-limits / flaky responses on some networks.
    private val netSemaphore = Semaphore(permits = 4)

    // Simple in-memory cache to avoid hammering Wikipedia (and to improve UI responsiveness).
    private val cacheMutex = Mutex()
    private val cache: MutableMap<String, WikiSummary?> = mutableMapOf()

    data class WikiThumbnail(
        val source: String?
    )

    data class WikiSummary(
        val title: String?,
        val description: String?,
        val extract: String?,
        val thumbnail: WikiThumbnail?
    )

    suspend fun fetchSummary(lang: String, title: String): WikiSummary? {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return null

        val key = "$lang:$cleanTitle"
        cacheMutex.withLock {
            if (cache.containsKey(key)) return cache[key]
        }

        val result = netSemaphore.withPermit {
            // 1) Prefer MediaWiki API (more reliable thumbs + redirects)
            fetchViaMediaWikiApi(lang, cleanTitle) ?: fetchViaRestSummary(lang, cleanTitle)
        }

        cacheMutex.withLock { cache[key] = result }
        return result
    }

    private fun fetchViaMediaWikiApi(lang: String, title: String): WikiSummary? {
        return try {
            val encoded = URLEncoder.encode(title, "UTF-8")
            val url = "https://$lang.wikipedia.org/w/api.php" +
                "?action=query&format=json&prop=extracts|pageimages" +
                "&exintro=1&explaintext=1&redirects=1&pithumbsize=600&titles=$encoded"

            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "StreamVault/1.0 (Android)")
                .header("Accept", "application/json")
                .build()

            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.d(TAG, "MediaWiki API failed: HTTP ${resp.code}")
                    return null
                }
                val body = resp.body?.string()?.takeIf { it.isNotBlank() } ?: return null
                val root = JsonParser.parseString(body).asJsonObject
                val query = root.getAsJsonObject("query") ?: return null
                val pages = query.getAsJsonObject("pages") ?: return null
                val firstEntry = pages.entrySet().firstOrNull()?.value?.asJsonObject ?: return null

                val pageTitle = firstEntry.get("title")?.asString
                val extract = firstEntry.get("extract")?.asString
                val thumbObj = firstEntry.getAsJsonObject("thumbnail")
                val thumb = thumbObj?.get("source")?.asString?.replace("http://", "https://")

                WikiSummary(
                    title = pageTitle ?: title,
                    description = null,
                    extract = extract,
                    thumbnail = if (!thumb.isNullOrBlank()) WikiThumbnail(thumb) else null
                )
            }
        } catch (e: Exception) {
            Log.d(TAG, "MediaWiki API failed: ${e.message}")
            null
        }
    }

    private fun fetchViaRestSummary(lang: String, title: String): WikiSummary? {
        return try {
            val encoded = URLEncoder.encode(title, "UTF-8")
            val url = "https://$lang.wikipedia.org/api/rest_v1/page/summary/$encoded"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "StreamVault/1.0 (Android)")
                .header("Accept", "application/json")
                .build()

            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.d(TAG, "REST summary failed: HTTP ${resp.code}")
                    return null
                }
                val body = resp.body?.string()?.takeIf { it.isNotBlank() } ?: return null
                val parsed = gson.fromJson(body, WikiSummary::class.java)
                val fixedThumb = parsed.thumbnail?.source?.replace("http://", "https://")
                parsed.copy(
                    thumbnail = if (!fixedThumb.isNullOrBlank()) WikiThumbnail(fixedThumb) else null
                )
            }
        } catch (e: Exception) {
            Log.d(TAG, "REST summary failed: ${e.message}")
            null
        }
    }
}
