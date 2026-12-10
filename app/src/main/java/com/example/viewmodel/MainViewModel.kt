package com.example.viewmodel

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DownloadedSongEntity
import com.example.data.local.LocalUserPrefs
import com.example.data.remote.BackendClientFactory
import com.example.data.remote.BackendHealthState
import com.example.data.remote.DriveFolderItem
import com.example.data.remote.ZingRepository
import com.example.data.remote.friendlyErrorMessage
import com.example.model.AlbumSummary
import com.example.model.ArtistSummary
import com.example.model.AudioQuality
import com.example.model.CatalogSongDto
import com.example.model.LikedSongDto
import com.example.model.PlaylistTrackDto
import com.example.model.RecentlyPlayedDto
import com.example.model.SearchHistoryDto
import com.example.model.Song
import com.example.model.SongSource
import com.example.model.StorageStats
import com.example.model.SyncStatusDto
import com.example.model.ThemeMode
import com.example.model.UserPlaylistDto
import com.example.model.UserProfileDto
import com.example.player.PlaybackController
import com.example.player.PlaybackUiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class HomeFeedData(
    val cloudSongs: List<Song> = emptyList(),
    val localSongs: List<Song> = emptyList(),
    val downloadedSongs: List<Song> = emptyList(),
    val allPlayableSongs: List<Song> = emptyList(),
    val trendingSongs: List<Song> = emptyList(),
    val recentlyAdded: List<Song> = emptyList(),
    val recommended: List<Song> = emptyList(),
    val albums: List<AlbumSummary> = emptyList(),
    val artists: List<ArtistSummary> = emptyList(),
    val languages: Map<String, List<Song>> = emptyMap(),
    val genres: Map<String, List<Song>> = emptyMap()
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: ZingRepository,
    val playbackController: PlaybackController,
    val currentUserId: String
) : ViewModel() {

    private val localSongsState: StateFlow<List<Song>> = repository.observeLocalSongs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _backendFallbackSongs = MutableStateFlow<List<Song>>(emptyList())
    private val _backendNextCursor = MutableStateFlow<String?>(null)
    private val _catalogLimit = MutableStateFlow(1500L)
    private val _isLoadingMoreCatalog = MutableStateFlow(false)
    val isLoadingMoreCatalog: StateFlow<Boolean> = _isLoadingMoreCatalog.asStateFlow()

    private val _hasAudioPermission = MutableStateFlow(false)
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _isSyncingDrive = MutableStateFlow(false)
    val isSyncingDrive: StateFlow<Boolean> = _isSyncingDrive.asStateFlow()

    private val _isConnectingDrive = MutableStateFlow(false)
    val isConnectingDrive: StateFlow<Boolean> = _isConnectingDrive.asStateFlow()

    private val _driveFolders = MutableStateFlow<List<DriveFolderItem>>(emptyList())
    val driveFolders: StateFlow<List<DriveFolderItem>> = _driveFolders.asStateFlow()

    private val _isLoadingDriveFolders = MutableStateFlow(false)
    val isLoadingDriveFolders: StateFlow<Boolean> = _isLoadingDriveFolders.asStateFlow()

    private val _backendHealth = MutableStateFlow<BackendHealthState>(
        if (BackendClientFactory.isBackendConfigured) BackendHealthState.Checking
        else BackendHealthState.NotConfigured
    )
    val backendHealth: StateFlow<BackendHealthState> = _backendHealth.asStateFlow()

    val playbackState: StateFlow<PlaybackUiState> = playbackController.state

    val localPrefs: StateFlow<LocalUserPrefs> = repository.preferencesStore.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LocalUserPrefs())

    val onboardingCompleted: StateFlow<Boolean?> = repository.observeOnboardingComplete(currentUserId)
        .map<Boolean, Boolean?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val userProfile: StateFlow<UserProfileDto?> = repository.observeUserProfile(currentUserId)
        .unwrapFirestoreErrors("userProfile") { null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val isAdmin: StateFlow<Boolean> = repository.observeIsAdmin(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val downloadsState: StateFlow<List<DownloadedSongEntity>> = repository.observeDownloads(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val catalogUiState: StateFlow<UiState<List<CatalogSongDto>>> =
        _catalogLimit
            .flatMapLatest { limit -> repository.observeAvailableCatalog(limit) }
            .map<List<CatalogSongDto>, UiState<List<CatalogSongDto>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Catalog stream error", firestoreError ?: error)
                emit(UiState.Error(friendlyErrorMessage(firestoreError ?: error, "Unable to load cloud catalog.")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val canLoadMoreCatalog: StateFlow<Boolean> = combine(
        catalogUiState,
        _catalogLimit,
        _backendNextCursor
    ) { catalogState, limit, nextCursor ->
        val firestoreMayHaveMore = catalogState is UiState.Success && catalogState.data.size >= limit.toInt()
        firestoreMayHaveMore || !nextCursor.isNullOrBlank()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val adminCatalog: StateFlow<List<CatalogSongDto>> = repository.observeAdminCatalog()
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val syncStatus: StateFlow<SyncStatusDto?> = repository.observeSyncStatus(currentUserId)
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val likedSongs: StateFlow<List<LikedSongDto>> = repository.observeLikedSongs(currentUserId)
        .unwrapFirestoreErrors("likedSongs") { emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val likedSongIds: StateFlow<Set<String>> = likedSongs
        .map { list -> list.map { it.songId.ifBlank { it.id } }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val playlists: StateFlow<List<UserPlaylistDto>> = repository.observePlaylists(currentUserId)
        .unwrapFirestoreErrors("playlists") { emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val recentlyPlayed: StateFlow<List<RecentlyPlayedDto>> = repository.observeRecentlyPlayed(currentUserId)
        .unwrapFirestoreErrors("recentlyPlayed") { emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val searchHistory: StateFlow<List<SearchHistoryDto>> = repository.observeSearchHistory(currentUserId)
        .unwrapFirestoreErrors("searchHistory") { emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val homeFeed: StateFlow<HomeFeedData> = combine(
        catalogUiState,
        downloadsState,
        localSongsState,
        recentlyPlayed,
        _backendFallbackSongs
    ) { catalogState, downloads, locals, recent, backendFallback ->
        val completedDownloadsMap = downloads
            .filter { it.status == "COMPLETED" && File(it.localFilePath).exists() }
            .associateBy { it.songId }

        val firestoreCloudSongs = when (catalogState) {
            is UiState.Success -> catalogState.data.map { dto ->
                val dl = completedDownloadsMap[dto.id]
                dto.toDomain(
                    isDownloaded = dl != null,
                    localFilePath = dl?.localFilePath ?: ""
                )
            }
            else -> emptyList()
        }

        val cloudSongs = if (firestoreCloudSongs.isNotEmpty()) {
            firestoreCloudSongs
        } else {
            backendFallback.map { s ->
                val dl = completedDownloadsMap[s.id]
                if (dl != null) s.copy(source = SongSource.DOWNLOADED, localFilePath = dl.localFilePath) else s
            }
        }

        val downloadedSongs = downloads
            .filter { it.status == "COMPLETED" && File(it.localFilePath).exists() }
            .map { it.toSong() }

        val mergedMap = LinkedHashMap<String, Song>()
        cloudSongs.forEach { mergedMap[it.id] = it }
        downloadedSongs.forEach { if (!mergedMap.containsKey(it.id)) mergedMap[it.id] = it }
        locals.forEach { mergedMap[it.id] = it }
        val allSongs = mergedMap.values.toList()

        val trending = cloudSongs
            .filter { it.trendingScore > 0L || it.playCount > 0L }
            .sortedByDescending { it.trendingScore + it.playCount }
            .take(15)

        val recentlyAdded = allSongs
            .sortedByDescending { it.addedEpochMs }
            .take(20)

        val recentArtists = recent.map { it.artist }.toSet()
        val recommended = allSongs
            .sortedByDescending { song ->
                var score = 0
                if (song.artist in recentArtists) score += 10
                if (song.source == SongSource.CLOUD || song.source == SongSource.DOWNLOADED) score += 2
                score
            }
            .take(15)

        val albums = allSongs
            .groupBy { "${it.album}__${it.artist}" }
            .values
            .map { group ->
                val first = group.first()
                AlbumSummary(
                    name = first.album,
                    artist = first.artist,
                    songCount = group.size,
                    artworkUrl = group.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl ?: ""
                )
            }
            .sortedByDescending { it.songCount }

        val artists = allSongs
            .groupBy { it.artist }
            .map { (name, group) ->
                ArtistSummary(
                    name = name,
                    songCount = group.size,
                    artworkUrl = group.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl ?: ""
                )
            }
            .sortedByDescending { it.songCount }

        val languages = allSongs.groupBy { it.language.ifBlank { "Other" } }
        val genres = allSongs.groupBy { it.genre.ifBlank { "Music" } }

        HomeFeedData(
            cloudSongs = cloudSongs,
            localSongs = locals,
            downloadedSongs = downloadedSongs,
            allPlayableSongs = allSongs,
            trendingSongs = trending,
            recentlyAdded = recentlyAdded,
            recommended = recommended,
            albums = albums,
            artists = artists,
            languages = languages,
            genres = genres
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), HomeFeedData())

    val isBackendConfigured: Boolean
        get() = BackendClientFactory.isBackendConfigured

    init {
        viewModelScope.launch {
            repository.ensureUserProfile().onSuccess { isNewProfile ->
                if (!isNewProfile) {
                    repository.preferencesStore.markOnboardingComplete(currentUserId)
                }
            }
        }
        viewModelScope.launch {
            repository.resetStaleDownloads()
        }
        viewModelScope.launch {
            var syncedOnce = false
            userProfile.collect { profile ->
                if (!syncedOnce && profile != null) {
                    syncedOnce = true
                    repository.syncLocalPrefsFromProfile(profile)
                    if (profile.createdAt != null && !repository.preferencesStore.observeOnboardingComplete(currentUserId).let { false }) {
                        // Existing profile already persisted in Firestore; mark onboarding complete if not newly created
                    }
                }
            }
        }
        viewModelScope.launch {
            downloadsState.collect { list ->
                _storageStats.value = repository.computeStorageStats(list)
            }
        }
        viewModelScope.launch {
            var prevStatus: String? = null
            syncStatus.collect { status ->
                val current = status?.status
                if (current == "syncing") {
                    _isSyncingDrive.value = true
                } else if (prevStatus == "syncing" && current != null) {
                    _isSyncingDrive.value = false
                    refreshBackendHealth(silent = true)
                    if (current == "error" && status.lastError.isNotBlank()) {
                        showMessage(status.lastError)
                    } else if (current == "idle") {
                        showMessage("Library sync complete (${status.totalTracks} songs).")
                    }
                }
                prevStatus = current
            }
        }
        refreshBackendHealth(silent = true)
    }

    fun completeOnboarding(displayName: String, quality: AudioQuality, downloadOnWifiOnly: Boolean) {
        viewModelScope.launch {
            repository.completeOnboarding(currentUserId, displayName, quality, downloadOnWifiOnly)
                .onFailure { err ->
                    showMessage(friendlyErrorMessage(err, "Preferences saved locally."))
                }
        }
    }

    fun checkLocalAudioPermission(context: Context) {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val granted = ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            onAudioPermissionResult(true)
        }
    }

    fun refreshBackendHealth(silent: Boolean = false) {
        viewModelScope.launch {
            if (!BackendClientFactory.isBackendConfigured) {
                _backendHealth.value = BackendHealthState.NotConfigured
                return@launch
            }
            _backendHealth.value = BackendHealthState.Checking
            val status = repository.checkBackendHealth()
            _backendHealth.value = status
            if (status is BackendHealthState.Connected) {
                repository.fetchBackendMusicPage(limit = 250).onSuccess { page ->
                    _backendFallbackSongs.value = page.songs
                    _backendNextCursor.value = page.nextCursor
                }
                if (!silent) {
                    showMessage("Connected to Music Cloud.")
                }
            } else if (!silent && status is BackendHealthState.Error) {
                showMessage(status.message)
            }
        }
    }

    fun loadMoreCatalogSongs() {
        if (_isLoadingMoreCatalog.value) return
        viewModelScope.launch {
            _isLoadingMoreCatalog.value = true
            _catalogLimit.update { it + 1000L }
            val cursor = _backendNextCursor.value
            if (!cursor.isNullOrBlank()) {
                repository.fetchBackendMusicPage(limit = 250, cursor = cursor).onSuccess { page ->
                    val merged = (_backendFallbackSongs.value + page.songs).distinctBy { it.id }
                    _backendFallbackSongs.value = merged
                    _backendNextCursor.value = page.nextCursor
                }
            }
            _isLoadingMoreCatalog.value = false
        }
    }

    fun onAudioPermissionResult(granted: Boolean) {
        _hasAudioPermission.value = granted
        if (granted) {
            refreshLocalAudio()
        }
    }

    fun refreshLocalAudio() {
        viewModelScope.launch {
            repository.scanLocalAudio()
        }
    }

    private fun resolveFullSong(song: Song): Song {
        val catalogMatch = homeFeed.value.allPlayableSongs.firstOrNull { it.id == song.id }
        return catalogMatch ?: song
    }

    private fun currentDownloadedPaths(): Map<String, String> =
        downloadsState.value
            .filter { it.status == "COMPLETED" }
            .associate { it.songId to it.localFilePath }

    fun playSong(song: Song, queue: List<Song> = listOf(song)) {
        val resolvedSong = resolveFullSong(song)
        val resolvedQueue = queue.map { resolveFullSong(it) }
        playbackController.playSong(resolvedSong, resolvedQueue, currentDownloadedPaths())
    }

    fun playNext(song: Song) {
        val resolved = resolveFullSong(song)
        playbackController.playNext(resolved, currentDownloadedPaths())
        showMessage("\"${resolved.title}\" will play next.")
    }

    fun removeFromQueue(index: Int) {
        playbackController.removeFromQueue(index)
    }

    fun retryPlayback() {
        playbackController.retryCurrent(currentDownloadedPaths())
    }

    fun toggleLike(song: Song) {
        val isCurrentlyLiked = likedSongIds.value.contains(song.id)
        viewModelScope.launch {
            val res = repository.toggleLike(song, isCurrentlyLiked)
            res.onFailure {
                showMessage(friendlyErrorMessage(it, "Could not update Liked Songs."))
            }
        }
    }

    fun downloadSong(song: Song) {
        viewModelScope.launch {
            val res = repository.downloadSong(song)
            res.onSuccess {
                showMessage("\"${song.title}\" saved for offline listening.")
            }.onFailure { err ->
                if (err !is CancellationException) {
                    showMessage(err.localizedMessage ?: "Download could not be completed.")
                }
            }
        }
    }

    fun cancelDownload(songId: String) {
        viewModelScope.launch {
            repository.cancelDownload(songId)
            showMessage("Download cancelled.")
        }
    }

    fun retryDownload(songId: String) {
        val target = homeFeed.value.allPlayableSongs.firstOrNull { it.id == songId }?.copy(source = SongSource.CLOUD)
            ?: downloadsState.value.firstOrNull { it.songId == songId }?.toSong()?.copy(source = SongSource.CLOUD, localFilePath = "")
            ?: return
        downloadSong(target)
    }

    fun removeDownload(songId: String) {
        viewModelScope.launch {
            repository.removeDownload(songId)
            showMessage("Removed from offline downloads.")
        }
    }

    fun observePlaylistTracks(playlistId: String): Flow<List<PlaylistTrackDto>> =
        repository.observePlaylistTracks(currentUserId, playlistId)
            .unwrapFirestoreErrors("playlistTracks") { emptyList() }

    fun createPlaylist(name: String, description: String = "", onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.createPlaylist(name, description)
                .onSuccess { id ->
                    showMessage("Created playlist \"$name\".")
                    onCreated(id)
                }
                .onFailure { err ->
                    showMessage(friendlyErrorMessage(err, "Could not create playlist."))
                }
        }
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, newName)
                .onSuccess { showMessage("Playlist renamed.") }
                .onFailure { showMessage(friendlyErrorMessage(it, "Could not rename playlist.")) }
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
                .onSuccess { showMessage("Playlist deleted.") }
                .onFailure { showMessage(friendlyErrorMessage(it, "Could not delete playlist.")) }
        }
    }

    fun addSongToPlaylist(playlistId: String, song: Song) {
        viewModelScope.launch {
            repository.addSongToPlaylist(playlistId, song)
                .onSuccess { showMessage("Added \"${song.title}\" to playlist.") }
                .onFailure { showMessage(friendlyErrorMessage(it, "Could not add track to playlist.")) }
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(playlistId, trackId)
                .onFailure { showMessage(friendlyErrorMessage(it, "Could not remove track.")) }
        }
    }

    fun movePlaylistTrack(playlistId: String, tracks: List<PlaylistTrackDto>, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            repository.reorderPlaylistTrack(playlistId, tracks, fromIndex, toIndex)
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun submitSearch(query: String) {
        _searchQuery.value = query
        if (query.trim().length >= 2) {
            viewModelScope.launch {
                repository.saveSearchQuery(query)
            }
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
        }
    }

    fun updatePreferences(
        displayName: String? = null,
        quality: AudioQuality? = null,
        streamOnWifiOnly: Boolean? = null,
        downloadOnWifiOnly: Boolean? = null,
        themeMode: ThemeMode? = null,
        gaplessPlayback: Boolean? = null
    ) {
        viewModelScope.launch {
            gaplessPlayback?.let {
                repository.preferencesStore.setGaplessPlayback(it)
            }
            if (displayName != null || quality != null || streamOnWifiOnly != null || downloadOnWifiOnly != null || themeMode != null) {
                repository.updateUserProfilePreferences(
                    displayName = displayName,
                    quality = quality,
                    streamOnWifiOnly = streamOnWifiOnly,
                    downloadOnWifiOnly = downloadOnWifiOnly,
                    themeMode = themeMode
                ).onFailure {
                    showMessage(friendlyErrorMessage(it, "Could not save settings."))
                }
            }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            repository.clearAppCache()
            _storageStats.value = repository.computeStorageStats(downloadsState.value)
            showMessage("Audio and image cache cleared.")
        }
    }

    fun startDriveConnect(onLaunchAuthUrl: (String) -> Unit) {
        viewModelScope.launch {
            _isConnectingDrive.value = true
            repository.startDriveConnect()
                .onSuccess { res ->
                    if (res.authUrl.isNotBlank()) {
                        onLaunchAuthUrl(res.authUrl)
                    } else {
                        showMessage("Unable to open Google Drive authorization link.")
                    }
                }
                .onFailure { err ->
                    showMessage(err.localizedMessage ?: "Failed to connect Google Drive.")
                }
            _isConnectingDrive.value = false
        }
    }

    fun disconnectDrive() {
        viewModelScope.launch {
            _isConnectingDrive.value = true
            repository.disconnectDrive()
                .onSuccess {
                    _driveFolders.value = emptyList()
                    refreshBackendHealth(silent = true)
                    showMessage("Google Drive disconnected.")
                }
                .onFailure { err ->
                    showMessage(err.localizedMessage ?: "Failed to disconnect Google Drive.")
                }
            _isConnectingDrive.value = false
        }
    }

    fun loadDriveFolders(query: String? = null) {
        viewModelScope.launch {
            _isLoadingDriveFolders.value = true
            repository.listDriveFolders(query)
                .onSuccess { folders ->
                    _driveFolders.value = folders
                }
                .onFailure { err ->
                    showMessage(err.localizedMessage ?: "Unable to list Google Drive folders.")
                }
            _isLoadingDriveFolders.value = false
        }
    }

    fun selectDriveFolder(folderId: String) {
        viewModelScope.launch {
            _isConnectingDrive.value = true
            repository.selectDriveFolder(folderId)
                .onSuccess { res ->
                    refreshBackendHealth(silent = true)
                    showMessage("Linked folder \"${res.folderName}\". Starting catalog sync...")
                    triggerAdminDriveSync(forceFull = false)
                }
                .onFailure { err ->
                    showMessage(err.localizedMessage ?: "Failed to select Drive folder.")
                }
            _isConnectingDrive.value = false
        }
    }

    fun triggerAdminDriveSync(forceFull: Boolean = false) {
        viewModelScope.launch {
            _isSyncingDrive.value = true
            repository.triggerDriveSync(forceFull)
                .onSuccess { res ->
                    if (res.status == "started") {
                        showMessage("Syncing your Google Drive music library in the background...")
                    } else {
                        _isSyncingDrive.value = false
                        refreshBackendHealth(silent = true)
                        showMessage("Drive sync complete: ${res.processed} updated (${res.totalTracks} available).")
                    }
                }
                .onFailure { err ->
                    _isSyncingDrive.value = false
                    refreshBackendHealth(silent = true)
                    showMessage(err.localizedMessage ?: "Drive sync failed.")
                }
        }
    }

    fun updateAdminSongMetadata(
        songId: String,
        title: String,
        artist: String,
        album: String,
        genre: String,
        language: String,
        availabilityStatus: String
    ) {
        viewModelScope.launch {
            repository.updateCatalogSongMetadata(
                songId, title, artist, album, genre, language, availabilityStatus
            ).onSuccess {
                showMessage("Catalog metadata updated.")
            }.onFailure { err ->
                showMessage(friendlyErrorMessage(err, "Failed to update track metadata."))
            }
        }
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearMessage() {
        _snackbarMessage.value = null
    }

    private fun <T> Flow<T>.unwrapFirestoreErrors(label: String, fallback: () -> T): Flow<T> =
        this.catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Stream error on $label", firestoreError ?: error)
            emit(fallback())
        }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "ZingMainVM"
    }
}
