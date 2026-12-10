package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.DownloadedSongEntity
import com.example.model.Song
import com.example.model.StorageStats
import com.example.ui.components.ArtworkTile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SongRow
import com.example.ui.components.formatBytes
import com.example.ui.theme.ZingEmerald
import com.example.ui.theme.ZingGold
import com.example.ui.theme.ZingGoldBright
import com.example.viewmodel.HomeFeedData

@Composable
fun AllSongsScreen(
    feed: HomeFeedData,
    likedSongIds: Set<String>,
    downloadsMap: Map<String, DownloadedSongEntity>,
    currentSongId: String?,
    canLoadMoreCatalog: Boolean = false,
    isLoadingMoreCatalog: Boolean = false,
    onLoadMoreCatalog: () -> Unit = {},
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownload: (String) -> Unit
) {
    var sortMode by remember { mutableStateOf(LibrarySortMode.DEFAULT) }
    val songs = remember(feed.allPlayableSongs, sortMode) {
        feed.allPlayableSongs.sortedByMode(sortMode)
    }

    Column(modifier = Modifier.fillMaxSize().testTag("all_songs_screen")) {
        SimpleTopBar(title = "All Songs", onBack = onBack)
        if (songs.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.LibraryMusic,
                title = "No songs available yet",
                subtitle = "Zing cloud catalog tracks and local device audio will appear together here."
            )
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 148.dp)) {
                item {
                    PlayAllBanner(
                        count = songs.size,
                        onPlayAll = { onPlaySong(songs.first(), songs) },
                        onShuffleAll = {
                            val shuffled = songs.shuffled()
                            onPlaySong(shuffled.first(), shuffled)
                        }
                    )
                    SortChipRow(selected = sortMode, onSelect = { sortMode = it })
                }
                items(songs, key = { "all_${it.id}" }) { song ->
                    SongRow(
                        song = song,
                        isPlaying = currentSongId == song.id,
                        isLiked = likedSongIds.contains(song.id),
                        downloadEntity = downloadsMap[song.id],
                        onPlayClick = { onPlaySong(song, songs) },
                        onLikeClick = { onToggleLike(song) },
                        onAddToPlaylistClick = { onAddToPlaylist(song) },
                        onDownloadClick = { onDownloadSong(song) },
                        onRemoveDownloadClick = { onRemoveDownload(song.id) }
                    )
                }
                if (canLoadMoreCatalog) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            OutlinedButton(
                                onClick = onLoadMoreCatalog,
                                enabled = !isLoadingMoreCatalog,
                                modifier = Modifier.testTag("load_more_all_songs")
                            ) {
                                if (isLoadingMoreCatalog) {
                                    CircularProgressIndicator(modifier = Modifier.width(16.dp).height(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text("Load More Cloud Tracks")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CloudMusicScreen(
    feed: HomeFeedData,
    likedSongIds: Set<String>,
    downloadsMap: Map<String, DownloadedSongEntity>,
    currentSongId: String?,
    canLoadMoreCatalog: Boolean = false,
    isLoadingMoreCatalog: Boolean = false,
    onLoadMoreCatalog: () -> Unit = {},
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownload: (String) -> Unit
) {
    var selectedLanguage by remember { mutableStateOf("All") }
    var sortMode by remember { mutableStateOf(LibrarySortMode.DEFAULT) }
    val languages = remember(feed.cloudSongs) {
        listOf("All") + feed.cloudSongs.map { it.language }.distinct().sorted()
    }
    val filtered = remember(selectedLanguage, sortMode, feed.cloudSongs) {
        val base = if (selectedLanguage == "All") {
            feed.cloudSongs
        } else {
            feed.cloudSongs.filter { it.language == selectedLanguage }
        }
        base.sortedByMode(sortMode)
    }

    Column(modifier = Modifier.fillMaxSize().testTag("cloud_music_screen")) {
        SimpleTopBar(title = "Zing Cloud Catalog", onBack = onBack)
        if (feed.cloudSongs.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.CloudQueue,
                title = "No cloud songs yet",
                subtitle = "Connect your Google Drive music folder in Settings to stream your songs with artwork and lyrics."
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(languages) { lang ->
                    FilterChip(
                        selected = selectedLanguage == lang,
                        onClick = { selectedLanguage = lang },
                        label = { Text(lang) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = ZingGoldBright
                        )
                    )
                }
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 148.dp)) {
                item {
                    PlayAllBanner(
                        count = filtered.size,
                        onPlayAll = { if (filtered.isNotEmpty()) onPlaySong(filtered.first(), filtered) },
                        onShuffleAll = {
                            if (filtered.isNotEmpty()) {
                                val shuffled = filtered.shuffled()
                                onPlaySong(shuffled.first(), shuffled)
                            }
                        }
                    )
                    SortChipRow(selected = sortMode, onSelect = { sortMode = it })
                }
                items(filtered, key = { "cld_${it.id}" }) { song ->
                    SongRow(
                        song = song,
                        isPlaying = currentSongId == song.id,
                        isLiked = likedSongIds.contains(song.id),
                        downloadEntity = downloadsMap[song.id],
                        onPlayClick = { onPlaySong(song, filtered) },
                        onLikeClick = { onToggleLike(song) },
                        onAddToPlaylistClick = { onAddToPlaylist(song) },
                        onDownloadClick = { onDownloadSong(song) },
                        onRemoveDownloadClick = { onRemoveDownload(song.id) }
                    )
                }
                if (canLoadMoreCatalog) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            OutlinedButton(
                                onClick = onLoadMoreCatalog,
                                enabled = !isLoadingMoreCatalog,
                                modifier = Modifier.testTag("load_more_cloud_songs")
                            ) {
                                if (isLoadingMoreCatalog) {
                                    CircularProgressIndicator(modifier = Modifier.width(16.dp).height(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text("Load More Cloud Tracks")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LocalMusicScreen(
    localSongs: List<Song>,
    hasAudioPermission: Boolean,
    likedSongIds: Set<String>,
    downloadsMap: Map<String, DownloadedSongEntity>,
    currentSongId: String?,
    onPermissionResult: (Boolean) -> Unit,
    onRefreshLocal: () -> Unit,
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String, String) -> Unit
) {
    val context = LocalContext.current
    val requiredPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = onPermissionResult
    )

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, requiredPermission) == PackageManager.PERMISSION_GRANTED
        onPermissionResult(granted)
    }

    var selectedTab by remember { mutableStateOf("Songs") }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var sortMode by remember { mutableStateOf(LibrarySortMode.DEFAULT) }
    val sortedLocal = remember(localSongs, sortMode) { localSongs.sortedByMode(sortMode) }

    Column(modifier = Modifier.fillMaxSize().testTag("local_music_screen")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SimpleTopBar(title = "Local Device Music", onBack = onBack)
            if (hasAudioPermission) {
                IconButton(onClick = onRefreshLocal, modifier = Modifier.testTag("local_rescan_button")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Rescan device audio", tint = ZingGold)
                }
            }
        }

        if (!hasAudioPermission) {
            EmptyStatePanel(
                icon = Icons.Rounded.PhoneAndroid,
                title = "Access device audio files",
                subtitle = "Grant audio library access to play MP3, FLAC, M4A, and WAV songs stored locally on your device. Local files never leave your device.",
                actionLabel = "Allow Audio Access",
                onActionClick = { permissionLauncher.launch(requiredPermission) }
            )
        } else if (localSongs.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.PhoneAndroid,
                title = "No local audio files found",
                subtitle = "No music files were detected on your device storage.",
                actionLabel = "Scan Again",
                onActionClick = onRefreshLocal
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(listOf("Songs", "Albums", "Artists", "Folders")) { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = {
                            selectedTab = tab
                            selectedFolder = null
                        },
                        label = { Text(tab) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = ZingGoldBright
                        )
                    )
                }
            }

            when (selectedTab) {
                "Songs" -> {
                    LazyColumn(contentPadding = PaddingValues(bottom = 148.dp)) {
                        item {
                            PlayAllBanner(
                                count = sortedLocal.size,
                                onPlayAll = { onPlaySong(sortedLocal.first(), sortedLocal) },
                                onShuffleAll = {
                                    val shuffled = sortedLocal.shuffled()
                                    onPlaySong(shuffled.first(), shuffled)
                                }
                            )
                            SortChipRow(selected = sortMode, onSelect = { sortMode = it })
                        }
                        items(sortedLocal, key = { it.id }) { song ->
                            SongRow(
                                song = song,
                                isPlaying = currentSongId == song.id,
                                isLiked = likedSongIds.contains(song.id),
                                downloadEntity = downloadsMap[song.id],
                                onPlayClick = { onPlaySong(song, sortedLocal) },
                                onLikeClick = { onToggleLike(song) },
                                onAddToPlaylistClick = { onAddToPlaylist(song) },
                                onArtistClick = { onOpenArtist(song.artist) },
                                onAlbumClick = { onOpenAlbum(song.album, song.artist) }
                            )
                        }
                    }
                }
                "Albums" -> {
                    val albums = remember(localSongs) {
                        localSongs.groupBy { "${it.album}__${it.artist}" }.values.toList()
                    }
                    LazyColumn(contentPadding = PaddingValues(bottom = 148.dp)) {
                        items(albums, key = { group -> "l_alb_${group.first().album}_${group.first().artist}" }) { group ->
                            val first = group.first()
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 6.dp)
                                    .clickable { onOpenAlbum(first.album, first.artist) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ArtworkTile(first.artworkUrl, first.album, size = 48.dp, cornerRadius = 10.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(first.album, style = MaterialTheme.typography.titleMedium)
                                        Text("${first.artist} • ${group.size} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                "Artists" -> {
                    val artists = remember(localSongs) {
                        localSongs.groupBy { it.artist }.entries.toList()
                    }
                    LazyColumn(contentPadding = PaddingValues(bottom = 148.dp)) {
                        items(artists, key = { (artist, _) -> "l_art_$artist" }) { (artist, group) ->
                            val artUrl = group.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl ?: ""
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 6.dp)
                                    .clickable { onOpenArtist(artist) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ArtworkTile(artUrl, artist, size = 48.dp, cornerRadius = 24.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(artist, style = MaterialTheme.typography.titleMedium)
                                        Text("${group.size} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                "Folders" -> {
                    val folders = remember(localSongs) {
                        localSongs.groupBy { it.folderName.ifBlank { "Device Storage" } }
                    }
                    val activeFolder = selectedFolder
                    if (activeFolder == null) {
                        LazyColumn(contentPadding = PaddingValues(bottom = 148.dp)) {
                            items(folders.entries.toList(), key = { (folder, _) -> "l_fld_$folder" }) { (folder, group) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedFolder = folder }
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Folder, null, tint = ZingGold)
                                    Spacer(Modifier.width(14.dp))
                                    Column {
                                        Text(folder, style = MaterialTheme.typography.titleMedium)
                                        Text("${group.size} audio files", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    } else {
                        val folderSongs = folders[activeFolder].orEmpty()
                        LazyColumn(contentPadding = PaddingValues(bottom = 148.dp)) {
                            item {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 6.dp)
                                        .clickable { selectedFolder = null },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "← All Folders / $activeFolder (${folderSongs.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ZingGoldBright,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                            items(folderSongs, key = { "fld_${it.id}" }) { song ->
                                SongRow(
                                    song = song,
                                    isPlaying = currentSongId == song.id,
                                    isLiked = likedSongIds.contains(song.id),
                                    downloadEntity = downloadsMap[song.id],
                                    onPlayClick = { onPlaySong(song, folderSongs) },
                                    onLikeClick = { onToggleLike(song) },
                                    onAddToPlaylistClick = { onAddToPlaylist(song) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DownloadedSongsScreen(
    downloadedSongs: List<Song>,
    downloadsMap: Map<String, DownloadedSongEntity>,
    storageStats: StorageStats,
    likedSongIds: Set<String>,
    currentSongId: String?,
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onRemoveDownload: (String) -> Unit
) {
    var sortMode by remember { mutableStateOf(LibrarySortMode.DEFAULT) }
    val sorted = remember(downloadedSongs, sortMode) { downloadedSongs.sortedByMode(sortMode) }

    Column(modifier = Modifier.fillMaxSize().testTag("downloaded_songs_screen")) {
        SimpleTopBar(title = "Downloaded", onBack = onBack)

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.75.dp, ZingEmerald.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Offline Library", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${downloadedSongs.size} tracks • ${formatBytes(storageStats.downloadedBytes)} used",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "READY OFFLINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = ZingEmerald
                )
            }
        }

        if (sorted.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.CloudDone,
                title = "No offline downloads yet",
                subtitle = "Tap Download on any eligible cloud song to listen offline without internet access."
            )
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 148.dp)) {
                item {
                    PlayAllBanner(
                        count = sorted.size,
                        onPlayAll = { onPlaySong(sorted.first(), sorted) },
                        onShuffleAll = {
                            val shuffled = sorted.shuffled()
                            onPlaySong(shuffled.first(), shuffled)
                        }
                    )
                    SortChipRow(selected = sortMode, onSelect = { sortMode = it })
                }
                items(sorted, key = { "dl_${it.id}" }) { song ->
                    SongRow(
                        song = song,
                        isPlaying = currentSongId == song.id,
                        isLiked = likedSongIds.contains(song.id),
                        downloadEntity = downloadsMap[song.id],
                        onPlayClick = { onPlaySong(song, sorted) },
                        onLikeClick = { onToggleLike(song) },
                        onAddToPlaylistClick = { onAddToPlaylist(song) },
                        onRemoveDownloadClick = { onRemoveDownload(song.id) },
                        trailingExtra = {
                            IconButton(onClick = { onRemoveDownload(song.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove download")
                            }
                        }
                    )
                }
            }
        }
    }
}
