package com.example.data.remote

import android.content.Context
import android.os.StatFs
import android.util.Log
import com.example.R
import com.example.data.local.DownloadedSongDao
import com.example.data.local.DownloadedSongEntity
import com.example.data.local.LocalAudioScanner
import com.example.data.local.LocalSongDao
import com.example.data.local.UserPreferencesDataStore
import com.example.data.local.ZingDatabase
import com.example.model.AudioQuality
import com.example.model.CatalogSongDto
import com.example.model.LikedSongDto
import com.example.model.LrcParser
import com.example.model.PlaylistTrackDto
import com.example.model.RecentlyPlayedDto
import com.example.model.SearchHistoryDto
import com.example.model.Song
import com.example.model.SongLyricsDto
import com.example.model.SongSource
import com.example.model.StorageStats
import com.example.model.SyncStatusDto
import com.example.model.SyncedLyricsState
import com.example.model.ThemeMode
import com.example.model.UserPlaylistDto
import com.example.model.UserProfileDto
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class BackendSongPage(
    val songs: List<Song>,
    val nextCursor: String?
)

class ZingRepository(
    private val appContext: Context,
    private val db: FirebaseFirestore,
    private val downloadDao: DownloadedSongDao,
    val preferencesStore: UserPreferencesDataStore,
    private val localScanner: LocalAudioScanner,
    val networkMonitor: NetworkMonitor = NetworkMonitor(appContext),
    private val localSongDao: LocalSongDao = ZingDatabase.getInstance(appContext).localSongDao()
) {
    constructor(context: Context) : this(
        appContext = context.applicationContext,
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        downloadDao = ZingDatabase.getInstance(context.applicationContext).downloadedSongDao(),
        preferencesStore = UserPreferencesDataStore(context.applicationContext),
        localScanner = LocalAudioScanner(context.applicationContext),
        networkMonitor = NetworkMonitor(context.applicationContext),
        localSongDao = ZingDatabase.getInstance(context.applicationContext).localSongDao()
    )

    private val auth = Firebase.auth
    private val okHttpClient by lazy { BackendClientFactory.createAuthorizedOkHttpClient() }
    private val backendService by lazy { BackendClientFactory.createService() }
    private val activeDownloadCalls = ConcurrentHashMap<String, Call>()

    suspend fun checkBackendHealth(): BackendHealthState = withContext(Dispatchers.IO) {
        val service = backendService ?: return@withContext BackendHealthState.NotConfigured
        if (!networkMonitor.isInternetAvailable()) {
            return@withContext BackendHealthState.Error(
                message = "No internet connection. Offline downloads and local device tracks still play.",
                errorKind = BackendErrorKind.NO_INTERNET
            )
        }
        return@withContext try {
            val res = service.getHealth()
            if (!res.status.equals("ok", ignoreCase = true)) {
                return@withContext BackendHealthState.Error(
                    message = "Cloud music service is temporarily unavailable.",
                    errorKind = BackendErrorKind.SYNCHRONIZATION_ERROR
                )
            }
            var cloudStatus: BackendCloudStatusResponse? = null
            if (auth.currentUser != null) {
                runCatching { service.verifyAuth() }.onFailure { err ->
                    val httpCode = (err as? retrofit2.HttpException)?.code()
                    if (httpCode == 401 || httpCode == 403) {
                        return@withContext BackendHealthState.Error(
                            message = "Please sign out and sign back in to refresh your cloud session.",
                            errorKind = BackendErrorKind.AUTHENTICATION_FAILED
                        )
                    }
                }
                cloudStatus = runCatching { service.getCloudStatus() }.getOrNull()
            }

            BackendHealthState.Connected(
                deliveryMode = cloudStatus?.deliveryMode ?: res.deliveryMode,
                driveFolderConfigured = cloudStatus?.driveFolderConfigured ?: res.driveFolderConfigured,
                driveCredentialsConfigured = cloudStatus?.driveCredentialsConfigured ?: res.driveCredentialsConfigured,
                driveAuthMode = cloudStatus?.driveAuthMode ?: res.driveAuthMode,
                oauthClientConfigured = cloudStatus?.oauthClientConfigured ?: res.oauthClientConfigured,
                driveConnectedEmail = cloudStatus?.driveConnectedEmail ?: res.driveConnectedEmail,
                driveFolderId = cloudStatus?.driveFolderId ?: res.driveFolderId,
                driveFolderName = cloudStatus?.driveFolderName ?: res.driveFolderName,
                needsReconnect = cloudStatus?.needsReconnect ?: res.needsReconnect,
                totalTracks = cloudStatus?.totalTracks ?: res.totalTracks,
                lastSyncedAt = cloudStatus?.lastSyncedAt ?: res.lastSyncedAt
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: retrofit2.HttpException) {
            val kind = when (e.code()) {
                401, 403 -> BackendErrorKind.AUTHENTICATION_FAILED
                502, 503 -> BackendErrorKind.SYNCHRONIZATION_ERROR
                else -> BackendErrorKind.SERVER_UNAVAILABLE
            }
            BackendHealthState.Error(
                message = "Unable to connect to Music Cloud right now. Please try again shortly.",
                errorKind = kind
            )
        } catch (e: Exception) {
            BackendHealthState.Error(
                message = "Unable to reach Music Cloud right now. Check your connection and retry.",
                errorKind = BackendErrorKind.SERVER_UNAVAILABLE
            )
        }
    }

    suspend fun fetchBackendMusicPage(limit: Int = 100, cursor: String? = null): Result<BackendSongPage> =
        withContext(Dispatchers.IO) {
            val service = backendService ?: return@withContext Result.failure(
                IllegalStateException("Music Cloud is not connected yet.")
            )
            if (!networkMonitor.isInternetAvailable()) {
                return@withContext Result.failure(IllegalStateException("No internet connection."))
            }
            return@withContext try {
                val page = service.listMusic(limit = limit, cursor = cursor)
                val mapped = page.items.map { dto ->
                    Song(
                        id = dto.id,
                        driveFileId = dto.driveFileId,
                        title = dto.title.ifBlank { "Untitled Track" },
                        artist = dto.artist.ifBlank { "Unknown Artist" },
                        album = dto.album.ifBlank { "Single" },
                        genre = dto.genre.ifBlank { "Music" },
                        language = dto.language.ifBlank { "Other" },
                        durationMs = dto.durationMs,
                        fileFormat = dto.fileFormat,
                        fileSizeBytes = dto.fileSizeBytes,
                        releaseYear = dto.releaseYear.toInt(),
                        artworkUrl = dto.artworkUrl,
                        lyricsId = dto.lyricsId,
                        source = SongSource.CLOUD,
                        availabilityStatus = dto.availabilityStatus,
                        metadataStatus = dto.metadataStatus,
                        playCount = dto.playCount,
                        trendingScore = dto.trendingScore,
                        downloadAllowed = dto.downloadAllowed
                    )
                }
                Result.success(BackendSongPage(songs = mapped, nextCursor = page.nextCursor))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Backend catalog page fetch failed: ${e.message}")
                Result.failure(e)
            }
        }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")
    }

    private fun offlineDir(): File {
        val dir = File(appContext.filesDir, "offline_audio")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    // --- USER PROFILE & ADMIN ROLE ---

    suspend fun ensureUserProfile(): Result<Boolean> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not authenticated"))
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val isNewlyCreated = !snap.exists()
            if (isNewlyCreated) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to (user.displayName?.take(80)?.ifBlank { null } ?: "Zing Listener"),
                    "email" to user.email?.take(160),
                    "photoUrl" to user.photoUrl?.toString()?.take(500),
                    "preferredQuality" to AudioQuality.HIGH.name,
                    "streamOnWifiOnly" to false,
                    "downloadOnWifiOnly" to true,
                    "themeMode" to ThemeMode.DARK.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(isNewlyCreated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeOnboardingComplete(userId: String): Flow<Boolean> =
        preferencesStore.observeOnboardingComplete(userId)

    suspend fun completeOnboarding(
        userId: String,
        displayName: String,
        quality: AudioQuality,
        downloadOnWifiOnly: Boolean
    ): Result<Unit> {
        preferencesStore.setAudioQuality(quality)
        preferencesStore.setDownloadOnWifiOnly(downloadOnWifiOnly)
        preferencesStore.markOnboardingComplete(userId)
        return updateUserProfilePreferences(
            displayName = displayName,
            quality = quality,
            downloadOnWifiOnly = downloadOnWifiOnly
        )
    }

    fun observeUserProfile(userId: String): Flow<UserProfileDto?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { it.toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                handleStreamError(error, OperationType.GET, "users/$userId", userId)
            }

    suspend fun updateUserProfilePreferences(
        displayName: String? = null,
        quality: AudioQuality? = null,
        streamOnWifiOnly: Boolean? = null,
        downloadOnWifiOnly: Boolean? = null,
        themeMode: ThemeMode? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            displayName?.trim()?.take(80)?.takeIf { it.isNotEmpty() }?.let { updates["displayName"] = it }
            quality?.let {
                updates["preferredQuality"] = it.name
                preferencesStore.setAudioQuality(it)
            }
            streamOnWifiOnly?.let {
                updates["streamOnWifiOnly"] = it
                preferencesStore.setStreamOnWifiOnly(it)
            }
            downloadOnWifiOnly?.let {
                updates["downloadOnWifiOnly"] = it
                preferencesStore.setDownloadOnWifiOnly(it)
            }
            themeMode?.let {
                updates["themeMode"] = it.name
                preferencesStore.setThemeMode(it)
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncLocalPrefsFromProfile(profile: UserProfileDto) {
        AudioQuality.entries.firstOrNull { it.name == profile.preferredQuality }?.let {
            preferencesStore.setAudioQuality(it)
        }
        ThemeMode.entries.firstOrNull { it.name == profile.themeMode }?.let {
            preferencesStore.setThemeMode(it)
        }
        preferencesStore.setStreamOnWifiOnly(profile.streamOnWifiOnly)
        preferencesStore.setDownloadOnWifiOnly(profile.downloadOnWifiOnly)
    }

    fun observeIsAdmin(userId: String): Flow<Boolean> =
        db.collection("admins").document(userId)
            .snapshots()
            .map { it.exists() }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(false)
            }

    // --- CENTRAL CLOUD CATALOG ---

    fun observeAvailableCatalog(limitCount: Long = 200L): Flow<List<CatalogSongDto>> = flow {
        val uid = requireUserId()
        val path = "songs"
        emitAll(
            db.collection("songs")
                .whereEqualTo("availabilityStatus", "available")
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CatalogSongDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeAdminCatalog(): Flow<List<CatalogSongDto>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("songs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CatalogSongDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, "songs", uid)
                }
        )
    }

    fun observeSyncStatus(userId: String): Flow<SyncStatusDto?> =
        db.collection("syncStatus").document("latest")
            .snapshots()
            .map { it.toObject(SyncStatusDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                handleStreamError(error, OperationType.GET, "syncStatus/latest", userId)
            }

    // --- LIKED SONGS ---

    fun observeLikedSongs(userId: String): Flow<List<LikedSongDto>> =
        db.collection("users").document(userId).collection("likedSongs")
            .snapshots()
            .map { snap ->
                snap.toObjects(LikedSongDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.likedAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "users/$userId/likedSongs", userId)
            }

    suspend fun toggleLike(song: Song, currentlyLiked: Boolean): Result<Boolean> {
        val safeId = sanitizeFirestoreId(song.id)
        var path = "users/${auth.currentUser?.uid ?: "none"}/likedSongs/$safeId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("likedSongs").document(safeId)
            path = docRef.path
            if (currentlyLiked) {
                docRef.delete().await()
                Result.success(false)
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "songId" to safeId,
                    "title" to song.title.take(200).ifBlank { "Untitled" },
                    "artist" to song.artist.take(200).ifBlank { "Unknown Artist" },
                    "album" to song.album.take(200).ifBlank { "Single" },
                    "artworkUrl" to song.artworkUrl.take(500).takeIf { it.isNotBlank() && !it.startsWith("content://") },
                    "durationMs" to song.durationMs.coerceAtLeast(0L),
                    "sourceType" to song.source.name,
                    "likedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- PLAYLISTS ---

    fun observePlaylists(userId: String): Flow<List<UserPlaylistDto>> =
        db.collection("users").document(userId).collection("playlists")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserPlaylistDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "users/$userId/playlists", userId)
            }

    fun observePlaylistTracks(userId: String, playlistId: String): Flow<List<PlaylistTrackDto>> =
        db.collection("users").document(userId)
            .collection("playlists").document(playlistId)
            .collection("tracks")
            .snapshots()
            .map { snap ->
                snap.toObjects(PlaylistTrackDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "users/$userId/playlists/$playlistId/tracks", userId)
            }

    suspend fun createPlaylist(name: String, description: String = ""): Result<String> {
        val cleanName = name.trim().take(80)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Playlist name cannot be empty"))
        var path = "users/${auth.currentUser?.uid ?: "none"}/playlists"
        return try {
            val uid = requireUserId()
            val playlistId = "pl_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = db.collection("users").document(uid)
                .collection("playlists").document(playlistId)
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "description" to description.trim().take(300).takeIf { it.isNotEmpty() },
                "songCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(playlistId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun renamePlaylist(playlistId: String, newName: String): Result<Unit> {
        val cleanName = newName.trim().take(80)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Playlist name cannot be empty"))
        var path = "users/${auth.currentUser?.uid ?: "none"}/playlists/$playlistId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("playlists").document(playlistId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "none"}/playlists/$playlistId"
        return try {
            val uid = requireUserId()
            val playlistRef = db.collection("users").document(uid)
                .collection("playlists").document(playlistId)
            path = playlistRef.path
            val tracksSnap = playlistRef.collection("tracks").get().await()
            val batch = db.batch()
            tracksSnap.documents.forEach { batch.delete(it.reference) }
            batch.delete(playlistRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addSongToPlaylist(playlistId: String, song: Song): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "none"}/playlists/$playlistId/tracks"
        return try {
            val uid = requireUserId()
            val playlistRef = db.collection("users").document(uid)
                .collection("playlists").document(playlistId)
            val tracksSnap = playlistRef.collection("tracks").get().await()
            val safeSongId = sanitizeFirestoreId(song.id)
            if (tracksSnap.documents.any { it.getString("songId") == safeSongId }) {
                return Result.success(Unit) // Avoid duplicate addition
            }
            val nextIndex = (tracksSnap.documents.maxOfOrNull { (it.getLong("orderIndex") ?: 0L) } ?: -1L) + 1L
            val trackId = "trk_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val trackRef = playlistRef.collection("tracks").document(trackId)
            path = trackRef.path

            val trackPayload = mapOf(
                "userId" to uid,
                "playlistId" to playlistId,
                "songId" to safeSongId,
                "title" to song.title.take(200).ifBlank { "Untitled" },
                "artist" to song.artist.take(200).ifBlank { "Unknown Artist" },
                "album" to song.album.take(200).ifBlank { "Single" },
                "artworkUrl" to song.artworkUrl.take(500).takeIf { it.isNotBlank() && !it.startsWith("content://") },
                "durationMs" to song.durationMs.coerceAtLeast(0L),
                "sourceType" to song.source.name,
                "orderIndex" to nextIndex,
                "addedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            trackRef.set(trackPayload).await()
            playlistRef.update(
                mapOf(
                    "songCount" to (tracksSnap.size() + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "none"}/playlists/$playlistId/tracks/$trackId"
        return try {
            val uid = requireUserId()
            val playlistRef = db.collection("users").document(uid)
                .collection("playlists").document(playlistId)
            val trackRef = playlistRef.collection("tracks").document(trackId)
            path = trackRef.path
            trackRef.delete().await()
            val remaining = playlistRef.collection("tracks").get().await().size().toLong()
            playlistRef.update(
                mapOf(
                    "songCount" to remaining,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun reorderPlaylistTrack(playlistId: String, tracks: List<PlaylistTrackDto>, fromIndex: Int, toIndex: Int): Result<Unit> {
        if (fromIndex !in tracks.indices || toIndex !in tracks.indices || fromIndex == toIndex) {
            return Result.success(Unit)
        }
        val mutable = tracks.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        var path = "users/${auth.currentUser?.uid ?: "none"}/playlists/$playlistId/tracks"
        return try {
            val uid = requireUserId()
            val tracksCol = db.collection("users").document(uid)
                .collection("playlists").document(playlistId)
                .collection("tracks")
            val batch = db.batch()
            mutable.forEachIndexed { idx, track ->
                batch.update(tracksCol.document(track.id), "orderIndex", idx.toLong())
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- RECENTLY PLAYED & SEARCH HISTORY ---

    fun observeRecentlyPlayed(userId: String): Flow<List<RecentlyPlayedDto>> =
        db.collection("users").document(userId).collection("recentlyPlayed")
            .orderBy("playedAt", Query.Direction.DESCENDING)
            .limit(25)
            .snapshots()
            .map { snap ->
                snap.toObjects(RecentlyPlayedDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "users/$userId/recentlyPlayed", userId)
            }

    suspend fun recordPlay(song: Song): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val safeId = sanitizeFirestoreId(song.id)
        val path = "users/$uid/recentlyPlayed/$safeId"
        return try {
            val docRef = db.collection("users").document(uid)
                .collection("recentlyPlayed").document(safeId)
            val payload = mapOf(
                "userId" to uid,
                "songId" to safeId,
                "title" to song.title.take(200).ifBlank { "Untitled" },
                "artist" to song.artist.take(200).ifBlank { "Unknown Artist" },
                "album" to song.album.take(200).ifBlank { "Single" },
                "artworkUrl" to song.artworkUrl.take(500).takeIf { it.isNotBlank() && !it.startsWith("content://") },
                "durationMs" to song.durationMs.coerceAtLeast(0L),
                "sourceType" to song.source.name,
                "playedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeSearchHistory(userId: String): Flow<List<SearchHistoryDto>> =
        db.collection("users").document(userId).collection("searchHistory")
            .orderBy("searchedAt", Query.Direction.DESCENDING)
            .limit(12)
            .snapshots()
            .map { snap ->
                snap.toObjects(SearchHistoryDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "users/$userId/searchHistory", userId)
            }

    suspend fun saveSearchQuery(query: String): Result<Unit> {
        val clean = query.trim().take(100)
        if (clean.length < 2) return Result.success(Unit)
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val docId = "q_${clean.lowercase().replace(Regex("[^a-z0-9]"), "_").take(40).ifBlank { "term" }}"
        val path = "users/$uid/searchHistory/$docId"
        return try {
            db.document(path).set(
                mapOf(
                    "userId" to uid,
                    "query" to clean,
                    "searchedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearSearchHistory(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid/searchHistory"
        return try {
            val snap = db.collection("users").document(uid).collection("searchHistory").get().await()
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- SYNCHRONIZED LYRICS ---

    suspend fun loadLyricsForSong(song: Song): SyncedLyricsState = withContext(Dispatchers.IO) {
        if (song.source == SongSource.LOCAL) {
            // Check companion .lrc file on device alongside local audio if present
            if (song.localFilePath.isNotBlank()) {
                val audioFile = File(song.localFilePath)
                val lrcFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
                if (lrcFile.exists() && lrcFile.canRead()) {
                    return@withContext LrcParser.parse(song.id, lrcFile.readText(), "Local LRC file")
                }
            }
            return@withContext SyncedLyricsState(
                songId = song.id,
                isAvailable = false,
                statusMessage = "No companion .lrc lyrics file found for this local track."
            )
        }

        val lyricsId = song.lyricsId.ifBlank { sanitizeFirestoreId(song.id) }
        // 1. Try Firestore authorized lyrics document
        try {
            val snap = db.collection("lyrics").document(lyricsId).get().await()
            if (snap.exists()) {
                val dto = snap.toObject(SongLyricsDto::class.java)
                if (dto != null && dto.available && dto.lrcContent.isNotBlank()) {
                    return@withContext LrcParser.parse(
                        song.id,
                        dto.lrcContent,
                        dto.sourceAttribution.ifBlank { "Zing Studio Catalog" }
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Firestore lyrics lookup failed for $lyricsId: ${e.message}")
        }

        // 2. Try backend lyrics endpoint if configured
        val service = backendService
        if (service != null) {
            try {
                val res = service.getLyrics(song.id)
                if (res.available && res.lrcContent.isNotBlank()) {
                    return@withContext LrcParser.parse(song.id, res.lrcContent, res.sourceAttribution)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Backend lyrics lookup failed for ${song.id}: ${e.message}")
            }
        }

        SyncedLyricsState(
            songId = song.id,
            isAvailable = false,
            statusMessage = "Synchronized lyrics are not available for this track."
        )
    }

    // --- OFFLINE DOWNLOADS & STORAGE ---

    fun observeDownloads(userId: String): Flow<List<DownloadedSongEntity>> =
        downloadDao.observeDownloadsForUser(userId)

    suspend fun resetStaleDownloads() = withContext(Dispatchers.IO) {
        val uid = auth.currentUser?.uid ?: return@withContext
        if (activeDownloadCalls.isEmpty()) {
            downloadDao.markStaleDownloadsInterrupted(uid)
        }
    }

    suspend fun downloadSong(song: Song): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = auth.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("Sign in required to download tracks."))
        if (song.source == SongSource.LOCAL) {
            return@withContext Result.failure(IllegalArgumentException("Local device tracks are already stored offline."))
        }
        if (!song.downloadAllowed) {
            return@withContext Result.failure(IllegalStateException("Offline download is restricted for this track."))
        }
        if (activeDownloadCalls.containsKey(song.id)) {
            return@withContext Result.success(Unit)
        }

        // Prevent duplicate download if already completed and file exists
        val existing = downloadDao.getDownload(uid, song.id)
        if (existing != null && existing.status == "COMPLETED" && File(existing.localFilePath).exists()) {
            return@withContext Result.success(Unit)
        }

        if (!BackendClientFactory.isBackendConfigured) {
            return@withContext Result.failure(
                IllegalStateException("Music Cloud is not connected yet. Offline and device tracks remain playable.")
            )
        }

        if (!networkMonitor.isInternetAvailable()) {
            return@withContext Result.failure(
                IllegalStateException("No internet connection. Connect to download this track for offline listening.")
            )
        }

        val prefs = preferencesStore.prefsFlow.first()
        if (prefs.downloadOnWifiOnly && !networkMonitor.isUnmeteredOrWifi()) {
            return@withContext Result.failure(
                IllegalStateException("Wi-Fi only downloads is enabled in Settings. Connect to Wi-Fi or turn off the toggle.")
            )
        }

        // Check device storage headroom (require at least 50 MB buffer + file size)
        val freeBytes = getFreeDeviceBytes()
        val requiredBytes = song.fileSizeBytes + 50L * 1024L * 1024L
        if (freeBytes < requiredBytes) {
            return@withContext Result.failure(
                IllegalStateException("Insufficient storage space on device for offline download.")
            )
        }

        val ext = song.fileFormat.ifBlank { "mp3" }.lowercase()
        val destFile = File(offlineDir(), "${uid}_${sanitizeFirestoreId(song.id)}.$ext")
        val tempFile = File(offlineDir(), "${uid}_${sanitizeFirestoreId(song.id)}.$ext.part")

        val existingBytes = if (tempFile.exists() && tempFile.length() > 0L) tempFile.length() else 0L
        val initialPct = if (existingBytes > 0L && song.fileSizeBytes > 0L) {
            ((existingBytes * 100L) / song.fileSizeBytes).toInt().coerceIn(0, 95)
        } else 0

        downloadDao.upsert(
            DownloadedSongEntity(
                songId = song.id,
                userId = uid,
                title = song.title,
                artist = song.artist,
                album = song.album,
                genre = song.genre,
                language = song.language,
                durationMs = song.durationMs,
                fileFormat = ext,
                fileSizeBytes = song.fileSizeBytes,
                localFilePath = destFile.absolutePath,
                artworkUrl = song.artworkUrl,
                downloadedAt = System.currentTimeMillis(),
                status = "DOWNLOADING",
                progressPercent = initialPct
            )
        )

        return@withContext try {
            val url = BackendClientFactory.buildDownloadUrl(song.id)
            var downloaded = existingBytes
            var expectedTotal = if (song.fileSizeBytes > 0L) song.fileSizeBytes else -1L
            var lastPct = -1

            while (true) {
                if (expectedTotal > 0L && downloaded >= expectedTotal && tempFile.exists() && tempFile.length() >= expectedTotal) {
                    break
                }

                val requestBuilder = Request.Builder().url(url).get()
                if (downloaded > 0L) {
                    requestBuilder.header("Range", "bytes=$downloaded-")
                }
                val call = okHttpClient.newCall(requestBuilder.build())
                activeDownloadCalls[song.id] = call

                var shouldContinue = false
                var completionError: Result<Unit>? = null

                call.execute().use { response ->
                    if (!response.isSuccessful && response.code != 206) {
                        val code = response.code
                        if (code == 416) {
                            val totalFrom416 = BackendClientFactory.parseContentRangeTotal(response.headers.toMultimap())
                            if (totalFrom416 != null && totalFrom416 > 0L && downloaded >= totalFrom416 && tempFile.exists()) {
                                expectedTotal = totalFrom416
                                return@use
                            }
                            tempFile.delete()
                        }
                        val msg = when (code) {
                            401, 403 -> "Download authorization denied."
                            404 -> "Track file not found on server."
                            else -> "Download failed (HTTP $code)."
                        }
                        downloadDao.updateProgress(uid, song.id, 0, "FAILED", msg)
                        completionError = Result.failure(IllegalStateException(msg))
                        return@use
                    }

                    val body = response.body ?: throw IllegalStateException("Empty download stream")
                    val isPartial = response.code == 206
                    val appendMode = isPartial && downloaded > 0L
                    if (!appendMode) {
                        downloaded = 0L
                    }

                    val rangeTotal = if (isPartial) {
                        BackendClientFactory.parseContentRangeTotal(response.headers.toMultimap())
                    } else null
                    val bodyLen = body.contentLength()
                    if (rangeTotal != null && rangeTotal > 0L) {
                        expectedTotal = rangeTotal
                    } else if (!isPartial && bodyLen > 0L) {
                        expectedTotal = bodyLen
                    } else if (expectedTotal <= 0L && bodyLen > 0L) {
                        expectedTotal = downloaded + bodyLen
                    }

                    var passBytes = 0L
                    body.byteStream().use { input ->
                        FileOutputStream(tempFile, appendMode).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                if (call.isCanceled()) {
                                    throw CancellationException("Download cancelled by user")
                                }
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                passBytes += read
                                if (expectedTotal > 0L) {
                                    val pct = ((downloaded * 100L) / expectedTotal).toInt().coerceIn(0, 99)
                                    if (pct != lastPct && pct % 5 == 0) {
                                        lastPct = pct
                                        downloadDao.updateProgress(uid, song.id, pct, "DOWNLOADING")
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    if (isPartial) {
                        if (passBytes == 0L) {
                            throw IllegalStateException("Download stream stalled before completion.")
                        }
                        if (expectedTotal > 0L && downloaded < expectedTotal) {
                            shouldContinue = true
                        }
                    }
                }

                completionError?.let { return@withContext it }
                if (!shouldContinue) break
            }

            if (!tempFile.exists() || tempFile.length() == 0L) {
                throw IllegalStateException("Downloaded file verification failed.")
            }
            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }

            downloadDao.upsert(
                DownloadedSongEntity(
                    songId = song.id,
                    userId = uid,
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    genre = song.genre,
                    language = song.language,
                    durationMs = song.durationMs,
                    fileFormat = ext,
                    fileSizeBytes = destFile.length(),
                    localFilePath = destFile.absolutePath,
                    artworkUrl = song.artworkUrl,
                    downloadedAt = System.currentTimeMillis(),
                    status = "COMPLETED",
                    progressPercent = 100
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            tempFile.delete()
            downloadDao.deleteDownload(uid, song.id)
            throw e
        } catch (e: Exception) {
            if (activeDownloadCalls[song.id]?.isCanceled() == true) {
                tempFile.delete()
                downloadDao.deleteDownload(uid, song.id)
                return@withContext Result.failure(CancellationException("Download cancelled"))
            }
            val partialPct = if (tempFile.exists() && song.fileSizeBytes > 0L) {
                ((tempFile.length() * 100L) / song.fileSizeBytes).toInt().coerceIn(0, 99)
            } else 0
            val errMsg = e.localizedMessage ?: "Download interrupted. Tap retry to resume."
            downloadDao.updateProgress(uid, song.id, partialPct, "FAILED", errMsg)
            Result.failure(e)
        } finally {
            activeDownloadCalls.remove(song.id)
        }
    }

    suspend fun cancelDownload(songId: String): Result<Unit> = withContext(Dispatchers.IO) {
        activeDownloadCalls.remove(songId)?.cancel()
        val uid = auth.currentUser?.uid ?: return@withContext Result.success(Unit)
        val existing = downloadDao.getDownload(uid, songId)
        if (existing != null && existing.status != "COMPLETED") {
            runCatching {
                File(offlineDir(), "${uid}_${sanitizeFirestoreId(songId)}.${existing.fileFormat.ifBlank { "mp3" }}.part").delete()
            }
            downloadDao.deleteDownload(uid, songId)
        }
        Result.success(Unit)
    }

    suspend fun removeDownload(songId: String): Result<Unit> = withContext(Dispatchers.IO) {
        activeDownloadCalls.remove(songId)?.cancel()
        val uid = auth.currentUser?.uid ?: return@withContext Result.failure(IllegalStateException("Not signed in"))
        val existing = downloadDao.getDownload(uid, songId)
        if (existing != null && existing.localFilePath.isNotBlank()) {
            runCatching { File(existing.localFilePath).delete() }
        }
        downloadDao.deleteDownload(uid, songId)
        Result.success(Unit)
    }

    fun observeLocalSongs(): Flow<List<Song>> =
        localSongDao.observeAllLocalSongs().map { entities -> entities.map { it.toSong() } }

    suspend fun scanLocalAudio(): List<Song> = withContext(Dispatchers.IO) {
        val scanned = localScanner.scanDeviceAudioEntities()
        localSongDao.reconcileCatalog(scanned)
        scanned.map { it.toSong() }
    }

    suspend fun computeStorageStats(downloadedEntities: List<DownloadedSongEntity>): StorageStats =
        withContext(Dispatchers.IO) {
            val completed = downloadedEntities.filter { it.status == "COMPLETED" }
            val downloadedBytes = completed.sumOf {
                val f = File(it.localFilePath)
                if (f.exists()) f.length() else it.fileSizeBytes
            }
            val cacheBytes = appContext.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            StorageStats(
                downloadedCount = completed.size,
                downloadedBytes = downloadedBytes,
                cacheBytes = cacheBytes,
                freeDeviceBytes = getFreeDeviceBytes()
            )
        }

    suspend fun clearAppCache(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            appContext.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        }.map { Unit }
    }

    // --- GOOGLE DRIVE OAUTH & ADMIN CATALOG OPERATIONS ---

    private fun extractHttpErrorMessage(err: Exception, fallback: String): String {
        if (err is retrofit2.HttpException) {
            val raw = runCatching { err.response()?.errorBody()?.string() }.getOrNull().orEmpty()
            val match = Regex("\"error\"\\s*:\\s*\"([^\"]+)\"").find(raw)
            if (match != null) return match.groupValues[1]
        }
        return err.localizedMessage ?: fallback
    }

    suspend fun startDriveConnect(): Result<DriveConnectStartResponse> = withContext(Dispatchers.IO) {
        val service = backendService ?: return@withContext Result.failure(
            IllegalStateException("Music Cloud is not connected yet.")
        )
        try {
            Result.success(service.startDriveConnect())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(extractHttpErrorMessage(e, "Failed to start Google Drive connection.")))
        }
    }

    suspend fun disconnectDrive(): Result<Unit> = withContext(Dispatchers.IO) {
        val service = backendService ?: return@withContext Result.failure(
            IllegalStateException("Music Cloud is not connected yet.")
        )
        try {
            service.disconnectDrive()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(extractHttpErrorMessage(e, "Failed to disconnect Google Drive.")))
        }
    }

    suspend fun listDriveFolders(query: String? = null): Result<List<DriveFolderItem>> = withContext(Dispatchers.IO) {
        val service = backendService ?: return@withContext Result.failure(
            IllegalStateException("Music Cloud is not connected yet.")
        )
        try {
            Result.success(service.listDriveFolders(query?.takeIf { it.isNotBlank() }).folders)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(extractHttpErrorMessage(e, "Unable to list Google Drive folders.")))
        }
    }

    suspend fun selectDriveFolder(folderId: String): Result<DriveFolderSelectResponse> = withContext(Dispatchers.IO) {
        val service = backendService ?: return@withContext Result.failure(
            IllegalStateException("Music Cloud is not connected yet.")
        )
        try {
            Result.success(service.selectDriveFolder(DriveFolderSelectRequest(folderId)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(extractHttpErrorMessage(e, "Unable to select Drive folder.")))
        }
    }

    suspend fun triggerDriveSync(forceFull: Boolean = false): Result<AdminSyncResponse> {
        val service = backendService ?: return Result.failure(
            IllegalStateException("Music Cloud is not connected yet.")
        )
        return try {
            val res = service.triggerDriveSync(AdminSyncRequest(forceFull = forceFull, async = true))
            Result.success(res)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(extractHttpErrorMessage(e, "Drive sync failed.")))
        }
    }

    suspend fun updateCatalogSongMetadata(
        songId: String,
        title: String,
        artist: String,
        album: String,
        genre: String,
        language: String,
        availabilityStatus: String
    ): Result<Unit> {
        val cleanTitle = title.trim().take(200)
        val cleanArtist = artist.trim().take(200)
        val cleanAlbum = album.trim().take(200)
        val cleanGenre = genre.trim().take(80)
        val cleanLang = language.trim().take(60)
        if (cleanTitle.isEmpty() || cleanArtist.isEmpty() || cleanAlbum.isEmpty() || cleanGenre.isEmpty() || cleanLang.isEmpty()) {
            return Result.failure(IllegalArgumentException("Title, artist, album, genre, and language cannot be empty."))
        }
        val path = "songs/$songId"
        return try {
            requireUserId()
            db.collection("songs").document(songId).update(
                mapOf(
                    "title" to cleanTitle,
                    "artist" to cleanArtist,
                    "album" to cleanAlbum,
                    "genre" to cleanGenre,
                    "language" to cleanLang,
                    "availabilityStatus" to availabilityStatus,
                    "metadataStatus" to "verified",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun getFreeDeviceBytes(): Long {
        return try {
            val stat = StatFs(appContext.filesDir.absolutePath)
            stat.availableBlocksLong * stat.blockSizeLong
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read free device storage: ${e.message}")
            0L
        }
    }

    private fun sanitizeFirestoreId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { "item" }

    private fun handleStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    private companion object {
        const val TAG = "ZingRepository"
    }
}
