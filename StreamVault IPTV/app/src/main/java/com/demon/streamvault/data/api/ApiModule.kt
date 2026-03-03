package com.demon.streamvault.data.api

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.demon.streamvault.data.credentials.CredentialsManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ApiModule {
    @Provides
    @Singleton
    fun provideHttpCache(@ApplicationContext context: Context): Cache {
        // 50 MB shared cache for API + image requests.
        val cacheDir = File(context.cacheDir, "http_cache")
        return Cache(cacheDir, 50L * 1024L * 1024L)
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        @ApplicationContext context: Context,
        cache: Cache,
        errorTracker: ApiErrorTracker
    ): OkHttpClient {
        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            // Debug: log full requests/responses for "series empty / playback URL" diagnostics.
            // Release: keep lightweight.
            // Use BODY level for detailed diagnostics (can be changed to BASIC for production)
            // Use BASIC level to avoid body spam - SERIES_RAW interceptor handles targeted logging
            level = if (isDebuggable) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        
        return OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .cache(cache)
            .addInterceptor(loggingInterceptor)
            .addInterceptor(Interceptor { chain ->
                val request = chain.request()
                val safeEndpoint = run {
                    // Never log username/password. Only log host + path + action (if present).
                    val action = request.url.queryParameter("action")
                    val base = "${request.url.scheme}://${request.url.host}${request.url.encodedPath}"
                    if (!action.isNullOrBlank()) "$base?action=$action" else base
                }
                val isImageRequest = isLikelyImageRequest(request)
                val response = try {
                    chain.proceed(request)
                } catch (e: Exception) {
                    // Some Xtream servers are HTTP-only but users accidentally save an https URL.
                    // OkHttp then throws: "Unable to parse TLS packet header".
                    // We recover by retrying the same request over plain HTTP.
                    val msg = (e.message ?: "").lowercase(Locale.ROOT)
                    // Some devices wrap this in different exception types (SSLException, IOException, etc.)
                    val isTlsPacketHeader = msg.contains("unable to parse tls packet header")
                    val isHttps = request.url.scheme.equals("https", ignoreCase = true)

                    if (isHttps && isTlsPacketHeader) {
                        val httpUrl = request.url.newBuilder()
                            .scheme("http")
                            .build()
                        android.util.Log.w(
                            "IPTV_NET",
                            "TLS packet header error. Retrying over HTTP: ${httpUrl.encodedPath}?action=${httpUrl.queryParameter("action") ?: ""}"
                        )
                        return@Interceptor chain.proceed(request.newBuilder().url(httpUrl).build())
                    }

                    if (isImageRequest) {
                        android.util.Log.w("IMG_NET", "Image request failed: $safeEndpoint (${e.message})")
                    } else {
                        errorTracker.trackError(
                            endpoint = safeEndpoint,
                            message = e.message ?: "Network error",
                            code = -1
                        )
                    }
                    throw e
                }
                
                // Fix 1: Log raw JSON for series calls using peekBody() (before body is consumed)
                val action = request.url.queryParameter("action")
                if (isDebuggable && action == "get_series") {
                    // Log redacted URL (without credentials) to verify endpoint
                    val redactedUrl = request.url.newBuilder()
                        .removeAllQueryParameters("username")
                        .removeAllQueryParameters("password")
                        .build()
                    android.util.Log.d("SERIES_URL", redactedUrl.toString())
                    
                    // Log raw JSON response
                    try {
                        val peek = response.peekBody(2048).string()
                        android.util.Log.d("SERIES_RAW", peek)
                    } catch (e: Exception) {
                        android.util.Log.w("SERIES_RAW", "Could not peek response body: ${e.message}")
                    }
                }
                
                if (!response.isSuccessful) {
                    // 304 is a cache validation success, not an error.
                    if (response.code == 304) {
                        return@Interceptor response
                    }
                    if (isImageRequest && (response.code == 404 || response.code == 410)) {
                        android.util.Log.w("IMG_NET", "Image missing: $safeEndpoint (${response.code})")
                    } else {
                        errorTracker.trackError(
                            endpoint = safeEndpoint,
                            message = response.message,
                            code = response.code
                        )
                    }
                }
                
                response
            })
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient): Retrofit {
        // Base URL will be set dynamically based on credentials
        return Retrofit.Builder()
            .baseUrl("http://example.com/") // Placeholder, will be replaced
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideImageLoader(
        @ApplicationContext context: Context,
        okHttpClient: OkHttpClient
    ): ImageLoader {
        val isLowRam = (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).isLowRamDevice
        val memPercent = if (isLowRam) 0.12 else 0.20
        val diskBytes = if (isLowRam) 60L * 1024L * 1024L else 120L * 1024L * 1024L
        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder(context)
                    .maxSizePercent(memPercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(context.cacheDir, "image_cache"))
                    .maxSizeBytes(diskBytes)
                    .build()
            }
            .okHttpClient(okHttpClient)
            .build()
    }

    @Provides
    @Singleton
    fun provideXtreamCodesApi(
        retrofit: Retrofit,
        credentialsManager: CredentialsManager
    ): XtreamCodesApiService {
        return XtreamCodesApiService(retrofit, credentialsManager)
    }

    private fun isLikelyImageRequest(request: okhttp3.Request): Boolean {
        val accept = request.header("Accept")?.lowercase(Locale.ROOT).orEmpty()
        if (accept.contains("image")) return true
        val path = request.url.encodedPath.lowercase(Locale.ROOT)
        return path.endsWith(".png") ||
            path.endsWith(".jpg") ||
            path.endsWith(".jpeg") ||
            path.endsWith(".webp") ||
            path.endsWith(".gif") ||
            path.endsWith(".svg")
    }
}
