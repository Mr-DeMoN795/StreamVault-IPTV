package com.demon.streamvault.data.api

import com.demon.streamvault.data.credentials.CredentialsManager
import okhttp3.ResponseBody
import retrofit2.Retrofit
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton
import com.demon.streamvault.data.model.ShortEpgResponse

@Singleton
class XtreamCodesApiService @Inject constructor(
    private val baseRetrofit: Retrofit,
    private val credentialsManager: CredentialsManager
) {
    private var api: XtreamCodesApi? = null
    private var currentBaseUrl: String? = null

    private fun getApi(): XtreamCodesApi {
        val currentApi = api
        val serverUrl = credentialsManager.getServerUrl()
        
        if (currentApi != null && serverUrl != null) {
            // Check if base URL matches (serverUrl is already normalized when saved)
            if (currentBaseUrl == serverUrl) {
                return currentApi
            }
        }
        
        // Create new API instance with current server URL
        if (serverUrl != null) {
            // Server URL is already normalized when saved, but ensure it's correct
            val normalizedUrl = UrlNormalizer.normalizeBaseUrl(serverUrl)

            // Reuse the app-wide OkHttpClient + converters from Hilt `Retrofit`.
            val retrofit = baseRetrofit.newBuilder()
                .baseUrl(normalizedUrl)
                .build()

            api = retrofit.create(XtreamCodesApi::class.java)
            currentBaseUrl = normalizedUrl
            return api!!
        }
        
        throw IllegalStateException("Server URL not configured")
    }

    suspend fun validateLogin(username: String, password: String): Result<XtreamResponse> {
        return try {
            val credentials = credentialsManager.getCredentials()
            if (credentials == null) {
                return Result.failure(IllegalStateException("Server URL not configured"))
            }
            
            val api = getApi()
            val response = api.validateLogin(username, password)
            
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                if (body.user_info?.auth == 1) {
                    Result.success(body)
                } else {
                    Result.failure(Exception("Authentication failed: ${body.user_info?.message}"))
                }
            } else {
                when (response.code()) {
                    401 -> Result.failure(Exception("Invalid credentials (401)"))
                    403 -> Result.failure(Exception("Access forbidden (403)"))
                    else -> Result.failure(Exception("Login failed: HTTP ${response.code()}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getLiveCategories(username: String, password: String): Result<List<CategoryResponse>> {
        return try {
            val api = getApi()
            val response = api.getLiveCategories(username, password)
            if (response.isSuccessful) {
                Result.success(response.body() ?: emptyList())
            } else {
                Result.failure(Exception("Failed to fetch live categories: HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getLiveStreams(username: String, password: String, categoryId: String? = null): Result<List<LiveStreamResponse>> {
        return try {
            val api = getApi()
            val response = api.getLiveStreams(username, password, "get_live_streams", categoryId)
            if (response.isSuccessful) {
                Result.success(response.body() ?: emptyList())
            } else {
                Result.failure(Exception("Failed to fetch live streams: HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getVodCategories(username: String, password: String): Result<List<CategoryResponse>> {
        return try {
            val api = getApi()
            val response = api.getVodCategories(username, password)
            if (response.isSuccessful) {
                Result.success(response.body() ?: emptyList())
            } else {
                Result.failure(Exception("Failed to fetch movie categories: HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getVodStreams(username: String, password: String, categoryId: String? = null): Result<List<MovieResponse>> {
        return try {
            val api = getApi()
            val response = api.getVodStreams(username, password, "get_vod_streams", categoryId)
            if (response.isSuccessful) {
                Result.success(response.body() ?: emptyList())
            } else {
                Result.failure(Exception("Failed to fetch movies: HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getSeriesCategories(username: String, password: String): Result<List<CategoryResponse>> {
        return try {
            val api = getApi()
            val response = api.getSeriesCategories(username, password)
            if (response.isSuccessful) {
                Result.success(response.body() ?: emptyList())
            } else {
                Result.failure(Exception("Failed to fetch series categories: HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getSeries(username: String, password: String, categoryId: String? = null): Result<List<SeriesResponse>> {
        return try {
            val api = getApi()
            val serverUrl = credentialsManager.getServerUrl() ?: "unknown"

            // Log exact API call URL (without password)
            val apiUrl = if (categoryId != null) {
                "$serverUrl/player_api.php?action=get_series&username=$username&category_id=$categoryId"
            } else {
                "$serverUrl/player_api.php?action=get_series&username=$username"
            }
            android.util.Log.d("SERIES_DEBUG", "Calling API: $apiUrl")

            // IMPORTANT:
            // Many Xtream servers are inconsistent (series_id may be NUMBER or STRING), and Gson can silently fail
            // and give an empty list. To guarantee correctness, fetch the raw JSON and parse defensively.
            val response = api.getSeriesRaw(username, password, action = "get_series", categoryId = categoryId)
            if (!response.isSuccessful) {
                android.util.Log.e("SERIES_DEBUG", "get_series failed: HTTP ${response.code()}, message: ${response.message()}")
                return Result.failure(Exception("Failed to fetch series: HTTP ${response.code()}"))
            }

            val raw = response.body()?.string()?.trim()
            if (raw.isNullOrBlank()) {
                android.util.Log.w("SERIES_DEBUG", "get_series returned empty body")
                return Result.success(emptyList())
            }

            // The interceptor already logs SERIES_RAW for action=get_series, but we still parse from raw here.
            val parsed = parseSeriesArray(raw)
            android.util.Log.d(
                "SERIES_DEBUG",
                "get_series raw parsed: items=${parsed.size}, categoryId=${categoryId ?: "<none>"}"
            )
            if (parsed.isNotEmpty()) {
                parsed.take(3).forEachIndexed { idx, it ->
                    android.util.Log.d("IPTV", "series item[$idx]=series_id=${it.series_id}, name=${it.name}, category_id=${it.category_id}")
                }
            }
            Result.success(parsed)
        } catch (e: Exception) {
            android.util.Log.e("SERIES_DEBUG", "get_series exception: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Parse Xtream series list defensively.
     * The server may return:
     *  - a JSON array: [ { .. }, { .. } ]
     *  - a wrapped object: { "series": [ ... ] }
     */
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

            // series_id can be NUMBER or STRING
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

    suspend fun getSeriesInfo(username: String, password: String, seriesId: String): Result<SeriesInfoResponse> {
        return try {
            val api = getApi()
            val response = api.getSeriesInfo(username, password, "get_series_info", seriesId)
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Result.failure(Exception("Failed to fetch series info: HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getVodInfo(username: String, password: String, vodId: String): Result<VodInfoResponse> {
        return try {
            val api = getApi()
            val response = api.getVodInfo(username, password, "get_vod_info", vodId)
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Result.failure(Exception("Failed to fetch VOD info: HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getShortEpg(username: String, password: String, streamId: Int, limit: Int = 20): Result<ShortEpgResponse> {
        return try {
            val api = getApi()
            // Xtream Codes API expects stream_id as a String query param
            val response = api.getShortEpg(username, password, "get_short_epg", streamId.toString(), limit)
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Result.failure(Exception("Failed to fetch EPG: HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
