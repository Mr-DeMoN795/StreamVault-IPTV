package com.demon.streamvault.data.provider

import com.demon.streamvault.data.api.*
import okhttp3.ResponseBody
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton
import org.json.JSONArray
import org.json.JSONObject

@Singleton
class XtreamCodesClient @Inject constructor(
    private val baseRetrofit: Retrofit
) {
    private val apiCache = LinkedHashMap<String, XtreamCodesApi>(8, 0.75f, true)

    private fun apiFor(baseUrl: String): XtreamCodesApi {
        val normalized = UrlNormalizer.normalizeBaseUrl(baseUrl)
        synchronized(apiCache) {
            apiCache[normalized]?.let { return it }
            val retrofit = baseRetrofit.newBuilder()
                .baseUrl(normalized)
                .build()
            val api = retrofit.create(XtreamCodesApi::class.java)
            apiCache[normalized] = api
            if (apiCache.size > 8) {
                val key = apiCache.keys.firstOrNull()
                if (key != null) apiCache.remove(key)
            }
            return api
        }
    }

    suspend fun validateLogin(baseUrl: String, username: String, password: String): Result<XtreamResponse> {
        return try {
            val api = apiFor(baseUrl)
            val response = api.validateLogin(username, password)
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                if (body.user_info?.auth == 1) Result.success(body)
                else Result.failure(Exception("Authentication failed: ${body.user_info?.message}"))
            } else {
                Result.failure(Exception("Login failed: HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getLiveCategories(baseUrl: String, username: String, password: String): Result<List<CategoryResponse>> =
        callList { apiFor(baseUrl).getLiveCategories(username, password) }

    suspend fun getLiveStreams(
        baseUrl: String,
        username: String,
        password: String,
        categoryId: String?
    ): Result<List<LiveStreamResponse>> =
        callList { apiFor(baseUrl).getLiveStreams(username, password, "get_live_streams", categoryId) }

    suspend fun getVodCategories(baseUrl: String, username: String, password: String): Result<List<CategoryResponse>> =
        callList { apiFor(baseUrl).getVodCategories(username, password) }

    suspend fun getVodStreams(
        baseUrl: String,
        username: String,
        password: String,
        categoryId: String?
    ): Result<List<MovieResponse>> =
        callList { apiFor(baseUrl).getVodStreams(username, password, "get_vod_streams", categoryId) }

    suspend fun getSeriesCategories(baseUrl: String, username: String, password: String): Result<List<CategoryResponse>> =
        callList { apiFor(baseUrl).getSeriesCategories(username, password) }

    suspend fun getSeries(
        baseUrl: String,
        username: String,
        password: String,
        categoryId: String?
    ): Result<List<SeriesResponse>> {
        return try {
            val api = apiFor(baseUrl)
            val response = api.getSeriesRaw(username, password, action = "get_series", categoryId = categoryId)
            if (!response.isSuccessful) {
                return Result.failure(Exception("Failed to fetch series: HTTP ${response.code()}"))
            }
            val raw = response.body()?.string()?.trim()
            if (raw.isNullOrBlank()) return Result.success(emptyList())
            Result.success(parseSeriesArray(raw))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getSeriesInfo(
        baseUrl: String,
        username: String,
        password: String,
        seriesId: String
    ): Result<SeriesInfoResponse> {
        return try {
            val api = apiFor(baseUrl)
            val response = api.getSeriesInfo(username, password, "get_series_info", seriesId)
            if (response.isSuccessful && response.body() != null) Result.success(response.body()!!)
            else Result.failure(Exception("Failed to fetch series info: HTTP ${response.code()}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getVodInfo(
        baseUrl: String,
        username: String,
        password: String,
        vodId: String
    ): Result<VodInfoResponse> {
        return try {
            val api = apiFor(baseUrl)
            val response = api.getVodInfo(username, password, "get_vod_info", vodId)
            if (response.isSuccessful && response.body() != null) Result.success(response.body()!!)
            else Result.failure(Exception("Failed to fetch VOD info: HTTP ${response.code()}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getShortEpg(
        baseUrl: String,
        username: String,
        password: String,
        streamId: Int,
        limit: Int
    ): Result<com.demon.streamvault.data.model.ShortEpgResponse> {
        return try {
            val api = apiFor(baseUrl)
            val response = api.getShortEpg(username, password, "get_short_epg", streamId.toString(), limit)
            if (response.isSuccessful && response.body() != null) Result.success(response.body()!!)
            else Result.failure(Exception("Failed to fetch EPG: HTTP ${response.code()}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun <T> callList(call: suspend () -> retrofit2.Response<List<T>>): Result<List<T>> {
        return try {
            val response = call()
            if (response.isSuccessful) Result.success(response.body() ?: emptyList())
            else Result.failure(Exception("HTTP ${response.code()}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseSeriesArray(raw: String): List<SeriesResponse> {
        val json = raw.trim()
        val array: JSONArray = when {
            json.startsWith("[") -> JSONArray(json)
            json.startsWith("{") -> {
                val obj = JSONObject(json)
                if (obj.has("series")) obj.getJSONArray("series") else JSONArray()
            }
            else -> JSONArray()
        }

        val out = ArrayList<SeriesResponse>(array.length())
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue

            val seriesIdLong = when {
                o.has("series_id") -> {
                    val v = o.opt("series_id")
                    when (v) {
                        is Number -> v.toLong()
                        is String -> v.toLongOrNull() ?: 0L
                        else -> 0L
                    }
                }
                else -> 0L
            }

            val name = o.optString("name", "").ifBlank { o.optString("title", "") }
            if (seriesIdLong == 0L || name.isBlank()) continue

            out.add(
                SeriesResponse(
                    num = if (o.has("num")) o.optInt("num") else null,
                    name = name,
                    series_id = seriesIdLong,
                    cover = o.optString("cover", null),
                    plot = o.optString("plot", null),
                    cast = o.optString("cast", null),
                    director = o.optString("director", null),
                    genre = o.optString("genre", null),
                    releaseDate = o.optString("releaseDate", null).ifBlank { o.optString("release_date", null) },
                    rating = o.optString("rating", null),
                    rating_5based = if (o.has("rating_5based")) o.optDouble("rating_5based") else null,
                    category_id = o.optString("category_id", null),
                    category_name = o.optString("category_name", null),
                    backdrop_path = null,
                    youtube_trailer = o.optString("youtube_trailer", null),
                    episode_run_time = o.optString("episode_run_time", null),
                    added = o.optString("added", null)
                )
            )
        }
        return out
    }
}
