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
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SongRow
import com.example.ui.components.formatBytes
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
    Column(modifier = Modifier.fillMaxSize().testTag("all_songs_screen")) {
        SimpleTopBar(title = "All Songs", onBack = onBack)
        if (feed.allPlayableSongs.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.LibraryMusic,
                title = "No songs available yet",
                subtitle = "Zing cloud catalog tracks and local device audio will appear together here."
            )
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
                item {
                    PlayAllBanner(count = feed.allPlayableSongs.size) {
                        onPlaySong(feed.allPlayableSongs.first(), feed.allPlayableSongs)
                    }
                }
                items(feed.allPlayableSongs, key = { "all_${it.id}" }) { song ->
                    SongRow(
                        song = song,
                        isPlaying = currentSongId == song.id,
                        isLiked = likedSongIds.contains(song.id),
                        downloadEntity = downloadsMap[song.id],
                        onPlayClick = { onPlaySong(song, feed.allPlayableSongs) },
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
    val languages = listOf("All") + feed.cloudSongs.map { it.language }.distinct().sorted()
    val filtered = if (selectedLanguage == "All") {
        feed.cloudSongs
    } else {
        feed.cloudSongs.filter { it.language == selectedLanguage }
    }

    Column(modifier = Modifier.fillMaxSize().testTag("cloud_music_screen")) {
        SimpleTopBar(title = "Cloud Music", onBack = onBack)
        if (feed.cloudSongs.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.CloudQueue,
                title = "No cloud tracks synchronized yet",
                subtitle = "Once Zing Music studio syncs tracks from the company catalog, they will stream here automatically."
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
                        label = { Text(lang) }
                    )
                }
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
                item {
                    PlayAllBanner(count = filtered.size) {
                        if (filtered.isNotEmpty()) onPlaySong(filtered.first(), filtered)
                    }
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

    Column(modifier = Modifier.fillMaxSize().testTag("local_music_screen")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SimpleTopBar(title = "Local Device Music", onBack = onBack)
            if (hasAudioPermission) {
                IconButton(onClick = onRefreshLocal) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Rescan device audio")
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
                        label = { Text(tab) }
                    )
                }
            }

            when (selectedTab) {
                "Songs" -> {
                    LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
                        item {
                            PlayAllBanner(count = localSongs.size) {
                                onPlaySong(localSongs.first(), localSongs)
                            }
                        }
                        items(localSongs, key = { it.id }) { song ->
                            SongRow(
                                song = song,
                                isPlaying = currentSongId == song.id,
                                isLiked = likedSongIds.contains(song.id),
                                downloadEntity = downloadsMap[song.id],
                                onPlayClick = { onPlaySong(song, localSongs) },
                                onLikeClick = { onToggleLike(song) },
                                onAddToPlaylistClick = { onAddToPlaylist(song) },
                                onArtistClick = { onOpenArtist(song.artist) },
                                onAlbumClick = { onOpenAlbum(song.album, song.artist) }
                            )
                        }
                    }
                }
                "Albums" -> {
                    val albums = localSongs.groupBy { "${it.album}__${it.artist}" }.values.toList()
                    LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
                        items(albums) { group ->
                            val first = group.first()
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 6.dp)
                                    .clickable { onOpenAlbum(first.album, first.artist) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(first.album, style = MaterialTheme.typography.titleMedium)
                                    Text("${first.artist} • ${group.size} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                "Artists" -> {
                    val artists = localSongs.groupBy { it.artist }.entries.toList()
                    LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
                        items(artists) { (artist, group) ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 6.dp)
                                    .clickable { onOpenArtist(artist) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(artist, style = MaterialTheme.typography.titleMedium)
                                    Text("${group.size} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                "Folders" -> {
                    val folders = localSongs.groupBy { it.folderName.ifBlank { "Device Storage" } }
                    val activeFolder = selectedFolder
                    if (activeFolder == null) {
                        LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
                            items(folders.entries.toList()) { (folder, group) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedFolder = folder }
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.primary)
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
                        LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
                            item {
                                Text(
                                    text = "← All Folders / $activeFolder",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clickable { selectedFolder = null }
                                        .padding(horizontal = 20.dp, vertical = 10.dp)
                                )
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
    Column(modifier = Modifier.fillMaxSize().testTag("downloaded_songs_screen")) {
        SimpleTopBar(title = "Downloaded", onBack = onBack)

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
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
                    "Plays without internet",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }

        if (downloadedSongs.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.CloudDone,
                title = "No offline downloads yet",
                subtitle = "Tap Download on any eligible cloud song to listen offline without internet access."
            )
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
                item {
                    PlayAllBanner(count = downloadedSongs.size) {
                        onPlaySong(downloadedSongs.first(), downloadedSongs)
                    }
                }
                items(downloadedSongs, key = { "dl_${it.id}" }) { song ->
                    SongRow(
                        song = song,
                        isPlaying = currentSongId == song.id,
                        isLiked = likedSongIds.contains(song.id),
                        downloadEntity = downloadsMap[song.id],
                        onPlayClick = { onPlaySong(song, downloadedSongs) },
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
