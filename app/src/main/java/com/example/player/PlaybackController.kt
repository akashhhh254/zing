package com.example.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.remote.BackendClientFactory
import com.example.data.remote.ZingRepository
import com.example.model.AudioQuality
import com.example.model.RepeatModeState
import com.example.model.Song
import com.example.model.SongSource
import com.example.model.SyncedLyricsState
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class PlaybackUiState(
    val currentSong: Song? = null,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val errorMessage: String? = null,
    val lyricsState: SyncedLyricsState = SyncedLyricsState(),
    val isLyricsLoading: Boolean = false
)

private data class PendingPlayRequest(
    val song: Song,
    val queue: List<Song>,
    val downloadedMap: Map<String, String>
)

class PlaybackController(
    context: Context,
    private val repository: ZingRepository
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var lyricsJob: Job? = null
    private var queueSongs: List<Song> = emptyList()
    private var pendingPlayRequest: PendingPlayRequest? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startProgressTicker() else stopProgressTicker()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _state.update {
                it.copy(
                    isBuffering = buffering,
                    durationMs = mediaController?.duration?.takeIf { d -> d > 0 } ?: it.currentSong?.durationMs ?: 0L
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val controller = mediaController ?: return
            val index = controller.currentMediaItemIndex
            val song = queueSongs.getOrNull(index)
            _state.update {
                it.copy(
                    currentSong = song,
                    currentIndex = index,
                    positionMs = 0L,
                    durationMs = song?.durationMs ?: 0L,
                    errorMessage = null
                )
            }
            if (song != null) {
                onSongActivated(song)
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            val mapped = when (repeatMode) {
                Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                else -> RepeatModeState.OFF
            }
            _state.update { it.copy(repeatMode = mapped) }
        }

        override fun onPlayerError(error: PlaybackException) {
            val friendly = when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                    "Network connection interrupted. Check internet or play downloaded/local tracks."
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                    "Unable to stream this track right now. Check your cloud connection and try again."
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                    "Audio file could not be located."
                else -> "Playback error occurred. Please try another track."
            }
            _state.update { it.copy(isPlaying = false, isBuffering = false, errorMessage = friendly) }
        }
    }

    init {
        connectController()
    }

    private fun connectController() {
        val token = SessionToken(appContext, ComponentName(appContext, ZingPlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val controller = future.get()
                mediaController = controller
                controller.addListener(playerListener)
                scope.launch {
                    val prefs = repository.preferencesStore.prefsFlow.first()
                    controller.shuffleModeEnabled = prefs.shuffleEnabled
                    controller.repeatMode = when (prefs.repeatMode) {
                        RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
                        RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
                        RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
                    }
                    _state.update {
                        it.copy(
                            shuffleEnabled = prefs.shuffleEnabled,
                            repeatMode = prefs.repeatMode
                        )
                    }
                }
                pendingPlayRequest?.let { req ->
                    pendingPlayRequest = null
                    playSong(req.song, req.queue, req.downloadedMap)
                }
            }
        }, MoreExecutors.directExecutor())
    }

    fun playSong(song: Song, queue: List<Song> = listOf(song), downloadedMap: Map<String, String> = emptyMap()) {
        scope.launch {
            val prefs = repository.preferencesStore.prefsFlow.first()
            playSongInternal(song, queue, downloadedMap, prefs.audioQuality, prefs.streamOnWifiOnly)
        }
    }

    private fun playSongInternal(
        song: Song,
        queue: List<Song>,
        downloadedMap: Map<String, String>,
        quality: AudioQuality,
        streamOnWifiOnly: Boolean
    ) {
        val effectiveQueue = if (queue.any { it.id == song.id }) queue else listOf(song)
        val startIndex = effectiveQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)

        val resolvedPairs = effectiveQueue.map { item ->
            val offlinePath = downloadedMap[item.id] ?: item.localFilePath
            val resolvedItem = when {
                offlinePath.isNotBlank() && File(offlinePath).exists() ->
                    item.copy(localFilePath = offlinePath, source = SongSource.DOWNLOADED)
                item.source == SongSource.DOWNLOADED && !item.id.startsWith("local_") ->
                    item.copy(localFilePath = "", source = SongSource.CLOUD)
                else -> item
            }
            resolvedItem to resolvePlayableUri(resolvedItem, quality)
        }

        val targetPair = resolvedPairs[startIndex]
        val targetSong = targetPair.first

        // Network & Wi-Fi-only guard for cloud streams (local & downloaded tracks always bypass)
        if (targetSong.source == SongSource.CLOUD) {
            if (!BackendClientFactory.isBackendConfigured) {
                showUnplayableState(
                    targetSong,
                    resolvedPairs.map { it.first },
                    startIndex,
                    "Music Cloud is not connected yet. Play Local Music or Downloaded tracks offline."
                )
                return
            }
            if (!repository.networkMonitor.isInternetAvailable()) {
                showUnplayableState(
                    targetSong,
                    resolvedPairs.map { it.first },
                    startIndex,
                    "You are offline. Connect to the internet or play Downloaded / Local tracks."
                )
                return
            }
            if (streamOnWifiOnly && !repository.networkMonitor.isUnmeteredOrWifi()) {
                showUnplayableState(
                    targetSong,
                    resolvedPairs.map { it.first },
                    startIndex,
                    "Wi-Fi only streaming is enabled in Settings. Switch to Wi-Fi or play offline tracks."
                )
                return
            }
        }

        if (targetPair.second == null) {
            showUnplayableState(
                targetSong,
                resolvedPairs.map { it.first },
                startIndex,
                "This track does not have a playable audio source."
            )
            return
        }

        val playablePairs = resolvedPairs.filter { it.second != null }
        val newStartIndex = playablePairs.indexOfFirst { it.first.id == targetSong.id }.coerceAtLeast(0)
        queueSongs = playablePairs.map { it.first }

        val mediaItems = playablePairs.map { (track, uri) ->
            buildMediaItem(track, uri!!)
        }

        val controller = mediaController
        if (controller == null) {
            pendingPlayRequest = PendingPlayRequest(song, queue, downloadedMap)
            connectController()
            _state.update {
                it.copy(
                    currentSong = targetSong,
                    queue = queueSongs,
                    currentIndex = newStartIndex,
                    isBuffering = true,
                    errorMessage = null
                )
            }
            return
        }

        controller.setMediaItems(mediaItems, newStartIndex, 0L)
        controller.prepare()
        controller.play()

        _state.update {
            it.copy(
                currentSong = queueSongs[newStartIndex],
                queue = queueSongs,
                currentIndex = newStartIndex,
                isBuffering = true,
                errorMessage = null
            )
        }
        onSongActivated(queueSongs[newStartIndex])
    }

    private fun showUnplayableState(
        targetSong: Song,
        queue: List<Song>,
        startIndex: Int,
        message: String
    ) {
        _state.update {
            it.copy(
                currentSong = targetSong,
                queue = queue,
                currentIndex = startIndex,
                isPlaying = false,
                isBuffering = false,
                errorMessage = message
            )
        }
        loadLyrics(targetSong)
    }

    private fun resolvePlayableUri(song: Song, quality: AudioQuality): Uri? {
        if (song.localFilePath.isNotBlank() && File(song.localFilePath).exists()) {
            return Uri.fromFile(File(song.localFilePath))
        }
        if (song.source == SongSource.LOCAL && song.localUri.isNotBlank()) {
            return Uri.parse(song.localUri)
        }
        if (song.source == SongSource.CLOUD && BackendClientFactory.isBackendConfigured) {
            val streamUrl = BackendClientFactory.buildStreamUrl(song.id, quality)
            if (streamUrl.isNotBlank()) return Uri.parse(streamUrl)
        }
        return null
    }

    private fun onSongActivated(song: Song) {
        scope.launch {
            repository.recordPlay(song)
        }
        loadLyrics(song)
    }

    private fun loadLyrics(song: Song) {
        lyricsJob?.cancel()
        lyricsJob = scope.launch {
            _state.update { it.copy(isLyricsLoading = true) }
            val result = repository.loadLyricsForSong(song)
            _state.update { it.copy(lyricsState = result, isLyricsLoading = false) }
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekTo(0L)
            }
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        controller.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3500L || !controller.hasPreviousMediaItem()) {
            controller.seekTo(0L)
        } else {
            controller.seekToPreviousMediaItem()
        }
    }

    private fun buildMediaItem(track: Song, uri: Uri): MediaItem {
        val artUri = when {
            track.artworkUrl.startsWith("/api/") && BackendClientFactory.isBackendConfigured ->
                Uri.parse("${BackendClientFactory.backendBaseUrl}${track.artworkUrl}")
            track.artworkUrl.isNotBlank() -> Uri.parse(track.artworkUrl)
            else -> null
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setDisplayTitle(track.title)
            .setSubtitle(track.artist)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setArtworkUri(artUri)
            .setExtras(Bundle().apply { putString("songId", track.id) })
            .build()
        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    fun playNext(song: Song, downloadedMap: Map<String, String> = emptyMap()) {
        val controller = mediaController
        if (controller == null || queueSongs.isEmpty()) {
            playSong(song, listOf(song), downloadedMap)
            return
        }
        scope.launch {
            val prefs = repository.preferencesStore.prefsFlow.first()
            val offlinePath = downloadedMap[song.id] ?: song.localFilePath
            val resolvedSong = if (offlinePath.isNotBlank() && File(offlinePath).exists()) {
                song.copy(localFilePath = offlinePath, source = SongSource.DOWNLOADED)
            } else song
            val uri = resolvePlayableUri(resolvedSong, prefs.audioQuality) ?: return@launch
            val insertAt = (controller.currentMediaItemIndex + 1).coerceIn(0, queueSongs.size)
            val mutableQueue = queueSongs.toMutableList()
            mutableQueue.add(insertAt, resolvedSong)
            queueSongs = mutableQueue
            controller.addMediaItem(insertAt, buildMediaItem(resolvedSong, uri))
            _state.update { it.copy(queue = queueSongs) }
        }
    }

    fun removeFromQueue(index: Int) {
        val controller = mediaController ?: return
        if (index !in queueSongs.indices || queueSongs.size <= 1) return
        val mutableQueue = queueSongs.toMutableList()
        mutableQueue.removeAt(index)
        queueSongs = mutableQueue
        controller.removeMediaItem(index)
        val newIndex = controller.currentMediaItemIndex.coerceIn(0, queueSongs.lastIndex)
        _state.update {
            it.copy(
                queue = queueSongs,
                currentIndex = newIndex,
                currentSong = queueSongs.getOrNull(newIndex)
            )
        }
    }

    fun retryCurrent(downloadedMap: Map<String, String> = emptyMap()) {
        val current = _state.value.currentSong ?: return
        val queue = _state.value.queue.ifEmpty { listOf(current) }
        playSong(current, queue, downloadedMap)
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val next = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = next
        scope.launch {
            repository.preferencesStore.setShuffleEnabled(next)
        }
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val nextPlayerMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = nextPlayerMode
        val mapped = when (nextPlayerMode) {
            Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
            Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
            else -> RepeatModeState.OFF
        }
        scope.launch {
            repository.preferencesStore.setRepeatMode(mapped)
        }
    }

    fun dismissError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun stopAndClear() {
        pendingPlayRequest = null
        stopProgressTicker()
        mediaController?.stop()
        mediaController?.clearMediaItems()
        queueSongs = emptyList()
        _state.value = PlaybackUiState()
    }

    private fun startProgressTicker() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0L }
                        ?: _state.value.currentSong?.durationMs
                        ?: 0L
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }
                }
                delay(250L)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    fun release() {
        pendingPlayRequest = null
        stopProgressTicker()
        lyricsJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        mediaController = null
    }
}
