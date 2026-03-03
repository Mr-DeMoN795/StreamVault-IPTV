package com.demon.streamvault.data.api

import okhttp3.ResponseBody
import com.google.gson.Gson
import com.google.gson.JsonElement
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query
import com.demon.streamvault.data.model.ShortEpgResponse

interface XtreamCodesApi {
    @GET("player_api.php")
    suspend fun validateLogin(
        @Query("username") username: String,
        @Query("password") password: String
    ): Response<XtreamResponse>

    @GET("player_api.php")
    suspend fun getLiveCategories(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_live_categories"
    ): Response<List<CategoryResponse>>

    @GET("player_api.php")
    suspend fun getLiveStreams(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_live_streams",
        @Query("category_id") categoryId: String? = null
    ): Response<List<LiveStreamResponse>>

    @GET("player_api.php")
    suspend fun getVodCategories(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_vod_categories"
    ): Response<List<CategoryResponse>>

    @GET("player_api.php")
    suspend fun getVodStreams(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_vod_streams",
        @Query("category_id") categoryId: String? = null
    ): Response<List<MovieResponse>>

    @GET("player_api.php")
    suspend fun getSeriesCategories(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_series_categories"
    ): Response<List<CategoryResponse>>

    @GET("player_api.php")
    suspend fun getSeries(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_series",
        @Query("category_id") categoryId: String? = null
    ): Response<List<SeriesResponse>>

    /**
     * Some Xtream servers return inconsistent types (e.g., series_id as number or string),
     * or very large payloads that can cause Gson parsing to fail silently.
     *
     * We fetch raw JSON and parse defensively in [XtreamCodesApiService] to guarantee
     * series items reach Room when the server provides them.
     */
    @GET("player_api.php")
    suspend fun getSeriesRaw(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_series",
        @Query("category_id") categoryId: String? = null
    ): Response<ResponseBody>

    @GET("player_api.php")
    suspend fun getSeriesInfo(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_series_info",
        @Query("series_id") seriesId: String
    ): Response<SeriesInfoResponse>

    // VOD details (movie info). Many providers do NOT include plot/cast in get_vod_streams.
    @GET("player_api.php")
    suspend fun getVodInfo(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_vod_info",
        @Query("vod_id") vodId: String
    ): Response<VodInfoResponse>

    /**
     * Short EPG for a single live stream.
     * Note: not all providers support EPG. In that case, `epg_listings` may be empty.
     */
    @GET("player_api.php")
    suspend fun getShortEpg(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_short_epg",
        @Query("stream_id") streamId: String,
        @Query("limit") limit: Int = 20
    ): Response<ShortEpgResponse>
}

// Response models
data class XtreamResponse(
    val user_info: UserInfo?,
    val server_info: ServerInfo?
)

data class UserInfo(
    val username: String?,
    val password: String?,
    val message: String?,
    val auth: Int?,
    val status: String?,
    val exp_date: String?,
    val is_trial: String?,
    val active_cons: String?,
    val created_at: String?,
    val max_connections: String?,
    val allowed_output_formats: List<String>?
)

data class ServerInfo(
    val url: String?,
    val port: String?,
    val https_port: String?,
    val server_protocol: String?,
    val rtmp_port: String?,
    val timezone: String?,
    val timestamp_now: Long?,
    val time_now: String?
)

data class CategoryResponse(
    val category_id: String?, // Some servers send null/missing
    val category_name: String?, // Some servers send null/missing
    val parent_id: Int? = 0
)

data class LiveStreamResponse(
    val num: Int?,
    val name: String,
    val stream_type: String?,
    val stream_id: String,
    val stream_icon: String?,
    val epg_channel_id: String?,
    val added: String?,
    val category_id: String?, // Made nullable - some servers return null
    val category_name: String?,
    val custom_sid: String?,
    val tv_archive: Int?,
    val direct_source: String?,
    val tv_archive_duration: Int?
)

data class MovieResponse(
    val num: Int?,
    val name: String,
    val stream_type: String?,
    val stream_id: String,
    val stream_icon: String?,
    val rating: String?,
    val rating_5based: Double?,
    val added: String?,
    val category_id: String?, // Made nullable - some servers return null
    val category_name: String?,
    val container_extension: String?,
    val custom_sid: String?,
    val direct_source: String?,
    val plot: String?,
    val cast: String?,
    val director: String?,
    val genre: String?,
    val releaseDate: String?,
    val duration: String?,
    val backdrop_path: JsonElement?,
    val cover: String? // Some APIs use 'cover' instead of 'stream_icon'
)

data class SeriesResponse(
    val num: Int?,
    val name: String,
    val series_id: Long,
    val cover: String?,
    val plot: String?,
    val cast: String?,
    val director: String?,
    val genre: String?,
    val releaseDate: String?,
    val rating: String?,
    val rating_5based: Double?,
    val category_id: String?, // Made nullable - some servers return null
    val category_name: String?,
    val backdrop_path: JsonElement?,
    val youtube_trailer: String?,
    val episode_run_time: String?,
    val added: String?
)

data class SeriesInfoResponse(
    val info: SeriesInfo?,
    val episodes: Map<String, List<EpisodeResponse>>?
)

// VOD info response shape varies by provider, but most return "info" and "movie_data".
data class VodInfoResponse(
    val info: VodInfo?,
    val movie_data: VodMovieData?
)

data class VodInfo(
    val name: String?,
    val plot: String?,
    val cast: String?,
    val director: String?,
    val genre: String?,
    val releaseDate: String?,
    val rating: String?,
    val duration: String?,
    val backdrop_path: JsonElement?,
    // Many providers use cover_big for better posters.
    val cover_big: String?
)

data class VodMovieData(
    val name: String?,
    val stream_id: String?,
    val added: String?,
    val category_id: String?
)

data class SeriesInfo(
    val name: String?,
    val cover: String?,
    val plot: String?,
    val cast: String?,
    val director: String?,
    val genre: String?,
    val releaseDate: String?,
    val rating: String?,
    val rating_5based: Double?,
    val backdrop_path: JsonElement?,
    val youtube_trailer: String?,
    val episode_run_time: String?
)

data class EpisodeResponse(
    val id: String,
    val episode_num: String,
    val title: String,
    val container_extension: String,
    val info: JsonElement?,
    val added: String?,
    val season: Int?,
    val direct_source: String?
)

data class EpisodeInfo(
    val plot: String?,
    val duration: String?,
    val movie_image: String?
)

private val episodeInfoGson = Gson()

fun EpisodeResponse.parseInfo(): EpisodeInfo? {
    val element = info ?: return null
    return try {
        when {
            element.isJsonObject -> episodeInfoGson.fromJson(element, EpisodeInfo::class.java)
            element.isJsonArray -> {
                val obj = element.asJsonArray.firstOrNull { it.isJsonObject }
                obj?.let { episodeInfoGson.fromJson(it, EpisodeInfo::class.java) }
            }
            else -> null
        }
    } catch (_: Exception) {
        null
    }
}

fun JsonElement?.asStringList(): List<String> {
    if (this == null || isJsonNull) return emptyList()
    return when {
        isJsonArray -> {
            asJsonArray.mapNotNull { element ->
                if (element.isJsonPrimitive && element.asJsonPrimitive.isString) {
                    element.asString
                } else null
            }
        }
        isJsonPrimitive && asJsonPrimitive.isString -> listOf(asString)
        else -> emptyList()
    }
}
