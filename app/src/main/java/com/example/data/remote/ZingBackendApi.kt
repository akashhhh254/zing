package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.example.model.AudioQuality
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.tasks.await
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class BackendHealthResponse(
    val status: String = "",
    val service: String = "",
    val deliveryMode: String = "drive",
    val driveFolderConfigured: Boolean = false,
    val driveCredentialsConfigured: Boolean = false
)

@JsonClass(generateAdapter = true)
data class BackendMusicItem(
    val id: String = "",
    val driveFileId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val genre: String = "Music",
    val language: String = "Other",
    val durationMs: Long = 0L,
    val fileFormat: String = "mp3",
    val fileSizeBytes: Long = 0L,
    val releaseYear: Long = 0L,
    val artworkUrl: String = "",
    val lyricsId: String = "",
    val availabilityStatus: String = "available",
    val metadataStatus: String = "auto",
    val playCount: Long = 0L,
    val trendingScore: Long = 0L,
    val downloadAllowed: Boolean = true
)

@JsonClass(generateAdapter = true)
data class BackendMusicPageResponse(
    val items: List<BackendMusicItem> = emptyList(),
    val nextCursor: String? = null
)

@JsonClass(generateAdapter = true)
data class BackendLyricsResponse(
    val songId: String = "",
    val lrcContent: String = "",
    val language: String = "Other",
    val hasWordTiming: Boolean = false,
    val available: Boolean = false,
    val sourceAttribution: String = ""
)

@JsonClass(generateAdapter = true)
data class AdminSyncRequest(
    val forceFull: Boolean = false
)

@JsonClass(generateAdapter = true)
data class AdminSyncResponse(
    val status: String = "",
    val processed: Int = 0,
    val totalTracks: Int = 0
)

@JsonClass(generateAdapter = true)
data class AdminSongPatchRequest(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val genre: String? = null,
    val language: String? = null,
    val releaseYear: Int? = null,
    val availabilityStatus: String? = null,
    val metadataStatus: String? = null,
    val downloadAllowed: Boolean? = null
)

sealed interface BackendHealthState {
    data object NotConfigured : BackendHealthState
    data object Checking : BackendHealthState
    data class Connected(
        val deliveryMode: String,
        val driveFolderConfigured: Boolean,
        val driveCredentialsConfigured: Boolean
    ) : BackendHealthState
    data class Error(val message: String) : BackendHealthState
}

interface ZingBackendService {
    @GET("health")
    suspend fun getHealth(): BackendHealthResponse

    @GET("api/music")
    suspend fun listMusic(
        @Query("limit") limit: Int = 50,
        @Query("cursor") cursor: String? = null,
        @Query("language") language: String? = null,
        @Query("genre") genre: String? = null,
        @Query("q") query: String? = null
    ): BackendMusicPageResponse

    @GET("api/music/{songId}")
    suspend fun getSongMetadata(@Path("songId") songId: String): BackendMusicItem

    @GET("api/music/{songId}/lyrics")
    suspend fun getLyrics(@Path("songId") songId: String): BackendLyricsResponse

    @POST("api/admin/sync")
    suspend fun triggerDriveSync(@Body body: AdminSyncRequest): AdminSyncResponse

    @PATCH("api/admin/songs/{songId}")
    suspend fun updateSongMetadata(
        @Path("songId") songId: String,
        @Body body: AdminSongPatchRequest
    ): Map<String, String>
}

object BackendClientFactory {
    private const val TAG = "BackendAuth"

    val backendBaseUrl: String
        get() = BuildConfig.ZING_BACKEND_URL.trim().trimEnd('/')

    val isBackendConfigured: Boolean
        get() = isValidBackendBaseUrl(backendBaseUrl)

    fun isValidBackendBaseUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed == "YOUR_ZING_BACKEND_URL") return false
        val parsed = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase() ?: return false
        val host = parsed.host?.lowercase() ?: return false
        if (scheme != "http" && scheme != "https") return false
        // Guard against mistakenly pasting a Google Drive folder URL as the backend URL
        if (host == "drive.google.com" || host == "docs.google.com") return false
        return true
    }

    fun buildStreamUrl(songId: String, quality: AudioQuality = AudioQuality.HIGH): String {
        if (!isBackendConfigured) return ""
        return "$backendBaseUrl/api/music/$songId/stream?quality=${quality.name.lowercase()}"
    }

    fun buildDownloadUrl(songId: String): String {
        if (!isBackendConfigured) return ""
        return "$backendBaseUrl/api/music/$songId/download"
    }

    private fun getBlockingIdToken(forceRefresh: Boolean): String? {
        return try {
            val user = Firebase.auth.currentUser ?: return null
            com.google.android.gms.tasks.Tasks.await(user.getIdToken(forceRefresh)).token
        } catch (e: Exception) {
            Log.w(TAG, "Failed to retrieve Firebase ID token (forceRefresh=$forceRefresh): ${e.message}")
            null
        }
    }

    fun createAuthorizedOkHttpClient(): OkHttpClient {
        val authInterceptor = Interceptor { chain ->
            val original: Request = chain.request()
            val token = getBlockingIdToken(forceRefresh = false)
            val builder = original.newBuilder()
            if (!token.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $token")
            }
            chain.proceed(builder.build())
        }

        // Single-retry Authenticator refreshes expired Firebase ID tokens cleanly during long streams/downloads
        val tokenRefreshAuthenticator = Authenticator { _, response ->
            if (response.request.header("X-Auth-Retried") != null) {
                return@Authenticator null
            }
            val freshToken = getBlockingIdToken(forceRefresh = true) ?: return@Authenticator null
            response.request.newBuilder()
                .header("Authorization", "Bearer $freshToken")
                .header("X-Auth-Retried", "1")
                .build()
        }

        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .authenticator(tokenRefreshAuthenticator)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    fun createService(): ZingBackendService? {
        if (!isBackendConfigured) return null
        val moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()
        val retrofit = Retrofit.Builder()
            .baseUrl("$backendBaseUrl/")
            .client(createAuthorizedOkHttpClient())
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
        return retrofit.create(ZingBackendService::class.java)
    }

    suspend fun fetchFreshFirebaseToken(): String? {
        val user = Firebase.auth.currentUser ?: return null
        return try {
            user.getIdToken(false).await().token
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch Firebase ID token: ${e.message}")
            null
        }
    }
}
