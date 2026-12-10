package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DownloadedSongEntity
import com.example.model.AudioQuality
import com.example.model.LrcParser
import com.example.model.RepeatModeState
import com.example.model.Song
import com.example.model.SongSource
import com.example.player.PlaybackUiState
import com.example.ui.components.ArtworkTile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ZingBrandLogo
import com.example.ui.components.formatDuration
import com.example.ui.theme.ZingEmerald
import com.example.ui.theme.ZingGold
import com.example.ui.theme.ZingGoldBright
import com.example.ui.theme.ZingObsidian
import com.example.ui.theme.ZingSurfaceElevated

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayerScreen(
    playbackState: PlaybackUiState,
    audioQuality: AudioQuality,
    isLiked: Boolean,
    downloadEntity: DownloadedSongEntity?,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDownload: (Song) -> Unit,
    onOpenLyrics: () -> Unit,
    onSelectQueueItem: (Song) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onRetryPlayback: () -> Unit,
    onDismissError: () -> Unit
) {
    val song = playbackState.currentSong
    var showQueueSheet by remember { mutableStateOf(false) }

    val duration = playbackState.durationMs.coerceAtLeast(1L)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPosition by remember { mutableFloatStateOf(0f) }
    val sliderValue = if (isScrubbing) scrubPosition else (playbackState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1F1B15), ZingObsidian, ZingObsidian)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("full_player_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("player_collapse_button")
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize player")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ZingBrandLogo(size = 16.dp, cornerRadius = 4.dp, withGoldBorder = false)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "NOW PLAYING",
                            style = MaterialTheme.typography.labelSmall,
                            color = ZingGold
                        )
                    }
                    Text(
                        text = song?.album?.ifBlank { "Zing Studio" } ?: "Zing Music",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { showQueueSheet = true },
                    modifier = Modifier.testTag("player_queue_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "Playback queue")
                }
            }

            if (song == null) {
                EmptyStatePanel(
                    icon = Icons.Rounded.PlayArrow,
                    title = "Nothing playing yet",
                    subtitle = "Select a song from Home, Search, or Your Library to start playback."
                )
                Spacer(Modifier.height(24.dp))
            } else {
                // Glowing Obsidian-Gold Artwork Stage
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(316.dp)
                                .background(
                                    Brush.radialGradient(
                                        listOf(ZingGold.copy(alpha = 0.24f), Color.Transparent)
                                    ),
                                    shape = CircleShape
                                )
                        )
                        ArtworkTile(
                            artworkUrl = song.artworkUrl,
                            title = song.title,
                            size = 286.dp,
                            cornerRadius = 24.dp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }

                    val sourceLabel = when {
                        downloadEntity?.status == "COMPLETED" || song.source == SongSource.DOWNLOADED -> "OFFLINE DOWNLOAD"
                        song.source == SongSource.LOCAL -> "DEVICE AUDIO"
                        else -> "CLOUD • ${audioQuality.bitrateLabel.uppercase()}"
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = ZingSurfaceElevated,
                        border = BorderStroke(0.75.dp, ZingGold.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = sourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sourceLabel.startsWith("OFFLINE")) ZingEmerald else ZingGoldBright,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                // Error notice with Retry + Dismiss
                playbackState.errorMessage?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onRetryPlayback) {
                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry")
                            }
                            IconButton(onClick = onDismissError) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss error", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Title, Artist, Like + Controls
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = song.artist,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onToggleLike(song) },
                            modifier = Modifier.testTag("player_like_button")
                        ) {
                            Icon(
                                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (isLiked) "Unlike" else "Like",
                                tint = if (isLiked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Seekbar
                    Slider(
                        value = sliderValue,
                        onValueChange = {
                            isScrubbing = true
                            scrubPosition = it
                        },
                        onValueChangeFinished = {
                            val targetMs = (scrubPosition * duration).toLong()
                            onSeekTo(targetMs)
                            isScrubbing = false
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = ZingGoldBright,
                            activeTrackColor = ZingGold
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("player_seek_bar")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val shownPos = if (isScrubbing) (scrubPosition * duration).toLong() else playbackState.positionMs
                        val remaining = (duration - shownPos).coerceAtLeast(0L)
                        Text(
                            text = formatDuration(shownPos),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "-${formatDuration(remaining)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // Primary transport controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onToggleShuffle,
                            modifier = Modifier.testTag("player_shuffle_button")
                        ) {
                            Icon(
                                Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (playbackState.shuffleEnabled) ZingGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onPrevious,
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("player_previous_button")
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(34.dp))
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(68.dp)
                                .clickable(onClick = onTogglePlayPause)
                                .testTag("player_play_pause_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (playbackState.isBuffering) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.5.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = onNext,
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("player_next_button")
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(34.dp))
                        }
                        IconButton(
                            onClick = onCycleRepeat,
                            modifier = Modifier.testTag("player_repeat_button")
                        ) {
                            val icon = if (playbackState.repeatMode == RepeatModeState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                            val tint = if (playbackState.repeatMode != RepeatModeState.OFF) ZingGold else MaterialTheme.colorScheme.onSurfaceVariant
                            Icon(icon, contentDescription = "Repeat", tint = tint)
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Secondary actions: Lyrics, Add to Playlist, Download
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onOpenLyrics,
                            modifier = Modifier.testTag("player_lyrics_button")
                        ) {
                            Icon(Icons.Rounded.Lyrics, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Lyrics")
                        }
                        TextButton(
                            onClick = { onAddToPlaylist(song) },
                            modifier = Modifier.testTag("player_add_playlist_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Playlist")
                        }
                        if (song.source != SongSource.LOCAL) {
                            val isDownloaded = downloadEntity?.status == "COMPLETED" || song.source == SongSource.DOWNLOADED
                            TextButton(
                                onClick = { if (!isDownloaded) onDownload(song) },
                                enabled = !isDownloaded && song.downloadAllowed,
                                modifier = Modifier.testTag("player_download_button")
                            ) {
                                Icon(
                                    imageVector = if (isDownloaded) Icons.Rounded.CloudDone else Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = if (isDownloaded) ZingEmerald else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        isDownloaded -> "Offline"
                                        downloadEntity?.status == "DOWNLOADING" -> "${downloadEntity.progressPercent}%"
                                        else -> "Download"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQueueSheet && playbackState.queue.isNotEmpty()) {
        ModalBottomSheet(onDismissRequest = { showQueueSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = "Up Next (${playbackState.queue.size})",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    itemsIndexed(playbackState.queue) { idx, item ->
                        val active = idx == playbackState.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectQueueItem(item)
                                    showQueueSheet = false
                                }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArtworkTile(item.artworkUrl, item.title, size = 44.dp, isPlaying = active)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (active) ZingGoldBright else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(item.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(formatDuration(item.durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (!active) {
                                IconButton(onClick = { onRemoveQueueItem(idx) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove from queue", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SynchronizedLyricsScreen(
    playbackState: PlaybackUiState,
    onBack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onTogglePlayPause: () -> Unit
) {
    val song = playbackState.currentSong
    val lyrics = playbackState.lyricsState
    val listState = rememberLazyListState()
    val activeIdx = LrcParser.activeLineIndex(lyrics.lines, playbackState.positionMs)

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0 && activeIdx < lyrics.lines.size) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1A1610), ZingObsidian, ZingObsidian)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("lyrics_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            if (song != null) {
                ArtworkTile(song.artworkUrl, song.title, size = 38.dp, cornerRadius = 8.dp)
                Spacer(Modifier.width(10.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song?.title ?: "Lyrics",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song?.artist ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (song != null) {
                IconButton(onClick = onTogglePlayPause) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                        tint = ZingGoldBright
                    )
                }
            }
        }

        when {
            playbackState.isLyricsLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ZingGold)
                }
            }
            !lyrics.isAvailable || lyrics.lines.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Lyrics,
                        title = "Lyrics Unavailable",
                        subtitle = lyrics.statusMessage.ifBlank {
                            "Authorized synchronized lyrics are not available for this track yet."
                        }
                    )
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    itemsIndexed(lyrics.lines) { index, line ->
                        val isActive = index == activeIdx
                        val lineModifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSeekTo(line.timeMs) }
                            .padding(vertical = 6.dp, horizontal = 8.dp)

                        if (line.words.isNotEmpty() && isActive) {
                            val annotated = buildAnnotatedString {
                                line.words.forEach { word ->
                                    val spoken = playbackState.positionMs >= word.startTimeMs
                                    withStyle(
                                        SpanStyle(
                                            color = if (spoken) ZingGoldBright else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                                            fontWeight = FontWeight.Bold
                                        )
                                    ) {
                                        append(word.text)
                                    }
                                }
                            }
                            Text(
                                text = annotated,
                                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 23.sp, lineHeight = 32.sp),
                                modifier = lineModifier
                            )
                        } else {
                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = if (isActive) 23.sp else 19.sp,
                                    lineHeight = 30.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isActive) ZingGoldBright else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = lineModifier
                            )
                        }
                    }

                    if (lyrics.attribution.isNotBlank()) {
                        item {
                            Surface(
                                color = ZingSurfaceElevated,
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Lyrics source: ${lyrics.attribution}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
