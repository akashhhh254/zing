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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DownloadedSongEntity
import com.example.model.LikedSongDto
import com.example.model.PlaylistTrackDto
import com.example.model.Song
import com.example.model.StorageStats
import com.example.model.UserPlaylistDto
import com.example.ui.components.ArtworkTile
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.SongRow
import com.example.ui.components.formatBytes
import com.example.ui.theme.ZingCrimson
import com.example.ui.theme.ZingEmerald
import com.example.ui.theme.ZingGold
import com.example.ui.theme.ZingGoldBright
import com.example.ui.theme.ZingObsidian
import com.example.ui.theme.ZingSky
import com.example.viewmodel.HomeFeedData

enum class LibrarySortMode(val label: String) {
    DEFAULT("Default"),
    TITLE("Title A–Z"),
    ARTIST("Artist")
}

fun List<Song>.sortedByMode(mode: LibrarySortMode): List<Song> = when (mode) {
    LibrarySortMode.DEFAULT -> this
    LibrarySortMode.TITLE -> sortedBy { it.title.lowercase() }
    LibrarySortMode.ARTIST -> sortedBy { it.artist.lowercase() }
}

@Composable
fun LibraryHubScreen(
    feed: HomeFeedData,
    likedSongs: List<LikedSongDto>,
    playlists: List<UserPlaylistDto>,
    storageStats: StorageStats,
    onOpenLikedSongs: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenPlaylistDetails: (String) -> Unit,
    onOpenDownloadedSongs: () -> Unit,
    onOpenDownloadManager: () -> Unit,
    onOpenLocalMusic: () -> Unit,
    onOpenCloudMusic: () -> Unit,
    onOpenAllSongs: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String, String) -> Unit,
    onCreatePlaylist: (String) -> Unit
) {
    var showCreatePlaylist by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_screen"),
        contentPadding = PaddingValues(bottom = 148.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Your Library", style = MaterialTheme.typography.displaySmall)
                    Text(
                        text = "${feed.allPlayableSongs.size} total tracks • ${playlists.size} playlists",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showCreatePlaylist = true },
                    modifier = Modifier.testTag("library_create_playlist_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create playlist", tint = ZingGold)
                }
            }
        }

        item {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LibraryCategoryRow(
                    icon = Icons.Rounded.Favorite,
                    accent = ZingCrimson,
                    title = "Liked Songs",
                    subtitle = "${likedSongs.size} favorite tracks",
                    onClick = onOpenLikedSongs,
                    testTag = "library_liked_card"
                )
                LibraryCategoryRow(
                    icon = Icons.Rounded.CloudDone,
                    accent = ZingEmerald,
                    title = "Downloaded",
                    subtitle = "${storageStats.downloadedCount} offline tracks • ${formatBytes(storageStats.downloadedBytes)}",
                    onClick = onOpenDownloadedSongs,
                    testTag = "library_downloaded_card"
                )
                LibraryCategoryRow(
                    icon = Icons.Rounded.DownloadForOffline,
                    accent = ZingGold,
                    title = "Download Management",
                    subtitle = "Active transfers & storage usage",
                    onClick = onOpenDownloadManager,
                    testTag = "library_download_manager_card"
                )
                LibraryCategoryRow(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    accent = ZingGoldBright,
                    title = "Playlists",
                    subtitle = "${playlists.size} personal playlists",
                    onClick = onOpenPlaylists,
                    testTag = "library_playlists_card"
                )
                LibraryCategoryRow(
                    icon = Icons.Rounded.CloudQueue,
                    accent = ZingSky,
                    title = "Cloud Music",
                    subtitle = "${feed.cloudSongs.size} Zing catalog tracks",
                    onClick = onOpenCloudMusic,
                    testTag = "library_cloud_card"
                )
                LibraryCategoryRow(
                    icon = Icons.Rounded.PhoneAndroid,
                    accent = ZingSky,
                    title = "Local Music",
                    subtitle = "${feed.localSongs.size} device audio files",
                    onClick = onOpenLocalMusic,
                    testTag = "library_local_card"
                )
                LibraryCategoryRow(
                    icon = Icons.Rounded.LibraryMusic,
                    accent = ZingGold,
                    title = "All Songs",
                    subtitle = "${feed.allPlayableSongs.size} unified tracks",
                    onClick = onOpenAllSongs,
                    testTag = "library_all_songs_card"
                )
            }
        }

        if (playlists.isNotEmpty()) {
            item {
                Spacer(Modifier.height(12.dp))
                SectionHeader(title = "Your Playlists", actionLabel = "See All", onActionClick = onOpenPlaylists)
            }
            items(playlists.take(5), key = { "lib_pl_${it.id}" }) { playlist ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPlaylistDetails(playlist.id) }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtworkTile(playlist.coverUrl, playlist.name, size = 50.dp, cornerRadius = 12.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(playlist.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${playlist.songCount} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (feed.albums.isNotEmpty()) {
            item {
                SectionHeader(title = "Albums (${feed.albums.size})")
            }
            items(feed.albums.take(4), key = { "lib_alb_${it.name}_${it.artist}" }) { album ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAlbum(album.name, album.artist) }
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtworkTile(album.artworkUrl, album.name, size = 48.dp, cornerRadius = 10.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(album.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${album.artist} • ${album.songCount} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (feed.artists.isNotEmpty()) {
            item {
                SectionHeader(title = "Artists (${feed.artists.size})")
            }
            items(feed.artists.take(4), key = { "lib_art_${it.name}" }) { artist ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenArtist(artist.name) }
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtworkTile(artist.artworkUrl, artist.name, size = 48.dp, cornerRadius = 24.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(artist.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${artist.songCount} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (showCreatePlaylist) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylist = false },
            onConfirm = { name ->
                showCreatePlaylist = false
                onCreatePlaylist(name)
            }
        )
    }
}

@Composable
private fun LibraryCategoryRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun LikedSongsScreen(
    likedSongs: List<LikedSongDto>,
    feed: HomeFeedData,
    downloadsMap: Map<String, DownloadedSongEntity>,
    currentSongId: String?,
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownload: (String) -> Unit
) {
    var sortMode by remember { mutableStateOf(LibrarySortMode.DEFAULT) }
    val resolvedSongs = remember(likedSongs, feed.allPlayableSongs, sortMode) {
        likedSongs.map { dto ->
            feed.allPlayableSongs.firstOrNull { it.id == dto.songId } ?: dto.toSong()
        }.sortedByMode(sortMode)
    }

    Column(modifier = Modifier.fillMaxSize().testTag("liked_songs_screen")) {
        SimpleTopBar(title = "Liked Songs", onBack = onBack)
        if (resolvedSongs.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.Favorite,
                title = "No liked songs yet",
                subtitle = "Tap the heart icon on any track to keep your favorites in your personal library."
            )
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 148.dp)) {
                item {
                    PlayAllBanner(
                        count = resolvedSongs.size,
                        onPlayAll = { onPlaySong(resolvedSongs.first(), resolvedSongs) },
                        onShuffleAll = {
                            val shuffled = resolvedSongs.shuffled()
                            onPlaySong(shuffled.first(), shuffled)
                        }
                    )
                    SortChipRow(selected = sortMode, onSelect = { sortMode = it })
                }
                items(resolvedSongs, key = { "liked_${it.id}" }) { song ->
                    SongRow(
                        song = song,
                        isPlaying = currentSongId == song.id,
                        isLiked = true,
                        downloadEntity = downloadsMap[song.id],
                        onPlayClick = { onPlaySong(song, resolvedSongs) },
                        onLikeClick = { onToggleLike(song) },
                        onAddToPlaylistClick = { onAddToPlaylist(song) },
                        onDownloadClick = { onDownloadSong(song) },
                        onRemoveDownloadClick = { onRemoveDownload(song.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun PlaylistsScreen(
    playlists: List<UserPlaylistDto>,
    onBack: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    var renamingPlaylist by remember { mutableStateOf<UserPlaylistDto?>(null) }

    Scaffold(
        modifier = Modifier.testTag("playlists_screen"),
        topBar = { SimpleTopBar(title = "Playlists", onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = ZingObsidian,
                modifier = Modifier.padding(bottom = 76.dp).testTag("playlists_fab_create")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create playlist")
            }
        }
    ) { padding ->
        if (playlists.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                EmptyStatePanel(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    title = "No playlists yet",
                    subtitle = "Organize your favorite cloud and local tracks into private playlists.",
                    actionLabel = "Create Playlist",
                    onActionClick = { showCreate = true }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(bottom = 148.dp)
            ) {
                items(playlists, key = { it.id }) { pl ->
                    var menuOpen by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPlaylist(pl.id) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtworkTile(pl.coverUrl, pl.name, size = 54.dp, cornerRadius = 12.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.name, style = MaterialTheme.typography.titleMedium)
                            Text("${pl.songCount} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Playlist options")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Rename") },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                    onClick = { menuOpen = false; renamingPlaylist = pl }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete") },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                    onClick = { menuOpen = false; onDeletePlaylist(pl.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreatePlaylistDialog(
            onDismiss = { showCreate = false },
            onConfirm = { name -> showCreate = false; onCreatePlaylist(name) }
        )
    }

    renamingPlaylist?.let { target ->
        CreatePlaylistDialog(
            initialName = target.name,
            title = "Rename Playlist",
            confirmLabel = "Save",
            onDismiss = { renamingPlaylist = null },
            onConfirm = { newName ->
                onRenamePlaylist(target.id, newName)
                renamingPlaylist = null
            }
        )
    }
}

@Composable
fun PlaylistDetailsScreen(
    playlist: UserPlaylistDto?,
    tracks: List<PlaylistTrackDto>,
    feed: HomeFeedData,
    likedSongIds: Set<String>,
    downloadsMap: Map<String, DownloadedSongEntity>,
    currentSongId: String?,
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onReorderTrack: (Int, Int) -> Unit,
    onRenamePlaylist: (String) -> Unit,
    onDeletePlaylist: () -> Unit
) {
    var showRename by remember { mutableStateOf(false) }
    val songs = tracks.map { trk ->
        feed.allPlayableSongs.firstOrNull { it.id == trk.songId } ?: trk.toSong()
    }

    Column(modifier = Modifier.fillMaxSize().testTag("playlist_details_screen")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = playlist?.name ?: "Playlist",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = { showRename = true }) {
                Icon(Icons.Rounded.Edit, contentDescription = "Rename playlist")
            }
            IconButton(onClick = {
                onDeletePlaylist()
                onBack()
            }) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete playlist")
            }
        }

        if (songs.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = "Playlist is empty",
                subtitle = "Open the options menu on any song to add it to \"${playlist?.name ?: "this playlist"}\"."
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
                }
                itemsIndexed(tracks, key = { _, t -> t.id }) { idx, track ->
                    val song = songs[idx]
                    SongRow(
                        song = song,
                        isPlaying = currentSongId == song.id,
                        isLiked = likedSongIds.contains(song.id),
                        downloadEntity = downloadsMap[song.id],
                        onPlayClick = { onPlaySong(song, songs) },
                        onLikeClick = { onToggleLike(song) },
                        onAddToPlaylistClick = { onAddToPlaylist(song) },
                        trailingExtra = {
                            Row {
                                if (idx > 0) {
                                    IconButton(onClick = { onReorderTrack(idx, idx - 1) }) {
                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                    }
                                }
                                if (idx < tracks.lastIndex) {
                                    IconButton(onClick = { onReorderTrack(idx, idx + 1) }) {
                                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(onClick = { onRemoveTrack(track.id) }) {
                                    Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = "Remove from playlist", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    if (showRename && playlist != null) {
        CreatePlaylistDialog(
            initialName = playlist.name,
            title = "Rename Playlist",
            confirmLabel = "Save",
            onDismiss = { showRename = false },
            onConfirm = { newName -> showRename = false; onRenamePlaylist(newName) }
        )
    }
}

@Composable
fun ArtistDetailsScreen(
    artistName: String,
    feed: HomeFeedData,
    likedSongIds: Set<String>,
    downloadsMap: Map<String, DownloadedSongEntity>,
    currentSongId: String?,
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownload: (String) -> Unit
) {
    var sortMode by remember { mutableStateOf(LibrarySortMode.DEFAULT) }
    val tracks = remember(artistName, feed.allPlayableSongs, sortMode) {
        feed.allPlayableSongs
            .filter { it.artist.equals(artistName, ignoreCase = true) }
            .sortedByMode(sortMode)
    }
    val artUrl = tracks.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl ?: ""

    Column(modifier = Modifier.fillMaxSize().testTag("artist_details_screen")) {
        SimpleTopBar(title = artistName, onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(bottom = 148.dp)) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(ZingGold.copy(alpha = 0.14f), Color.Transparent)
                            )
                        )
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ArtworkTile(artUrl, artistName, size = 152.dp, cornerRadius = 76.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(artistName, style = MaterialTheme.typography.headlineLarge)
                    Text("${tracks.size} tracks available", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (tracks.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onPlaySong(tracks.first(), tracks) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = ZingObsidian)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Play Artist", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    val shuffled = tracks.shuffled()
                                    onPlaySong(shuffled.first(), shuffled)
                                }
                            ) {
                                Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Shuffle")
                            }
                        }
                    }
                }
                if (tracks.isNotEmpty()) {
                    SortChipRow(selected = sortMode, onSelect = { sortMode = it })
                }
            }
            items(tracks, key = { "art_trk_${it.id}" }) { song ->
                SongRow(
                    song = song,
                    isPlaying = currentSongId == song.id,
                    isLiked = likedSongIds.contains(song.id),
                    downloadEntity = downloadsMap[song.id],
                    onPlayClick = { onPlaySong(song, tracks) },
                    onLikeClick = { onToggleLike(song) },
                    onAddToPlaylistClick = { onAddToPlaylist(song) },
                    onDownloadClick = { onDownloadSong(song) },
                    onRemoveDownloadClick = { onRemoveDownload(song.id) }
                )
            }
        }
    }
}

@Composable
fun AlbumDetailsScreen(
    albumName: String,
    artistName: String,
    feed: HomeFeedData,
    likedSongIds: Set<String>,
    downloadsMap: Map<String, DownloadedSongEntity>,
    currentSongId: String?,
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownload: (String) -> Unit
) {
    var sortMode by remember { mutableStateOf(LibrarySortMode.DEFAULT) }
    val tracks = remember(albumName, artistName, feed.allPlayableSongs, sortMode) {
        feed.allPlayableSongs
            .filter { it.album.equals(albumName, ignoreCase = true) && it.artist.equals(artistName, ignoreCase = true) }
            .sortedByMode(sortMode)
    }
    val artUrl = tracks.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl ?: ""

    Column(modifier = Modifier.fillMaxSize().testTag("album_details_screen")) {
        SimpleTopBar(title = albumName, onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(bottom = 148.dp)) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(ZingGold.copy(alpha = 0.14f), Color.Transparent)
                            )
                        )
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ArtworkTile(artUrl, albumName, size = 188.dp, cornerRadius = 20.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(albumName, style = MaterialTheme.typography.headlineLarge)
                    Text("$artistName • ${tracks.size} tracks", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (tracks.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onPlaySong(tracks.first(), tracks) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = ZingObsidian)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Play Album", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    val shuffled = tracks.shuffled()
                                    onPlaySong(shuffled.first(), shuffled)
                                }
                            ) {
                                Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Shuffle")
                            }
                        }
                    }
                }
                if (tracks.isNotEmpty()) {
                    SortChipRow(selected = sortMode, onSelect = { sortMode = it })
                }
            }
            items(tracks, key = { "alb_trk_${it.id}" }) { song ->
                SongRow(
                    song = song,
                    isPlaying = currentSongId == song.id,
                    isLiked = likedSongIds.contains(song.id),
                    downloadEntity = downloadsMap[song.id],
                    onPlayClick = { onPlaySong(song, tracks) },
                    onLikeClick = { onToggleLike(song) },
                    onAddToPlaylistClick = { onAddToPlaylist(song) },
                    onDownloadClick = { onDownloadSong(song) },
                    onRemoveDownloadClick = { onRemoveDownload(song.id) }
                )
            }
        }
    }
}

@Composable
fun SimpleTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PlayAllBanner(
    count: Int,
    onPlayAll: () -> Unit,
    onShuffleAll: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("$count tracks", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onShuffleAll != null && count > 1) {
                OutlinedButton(onClick = onShuffleAll) {
                    Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Shuffle")
                }
            }
            Button(
                onClick = onPlayAll,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = ZingObsidian
                )
            ) {
                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Play All", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun SortChipRow(
    selected: LibrarySortMode,
    onSelect: (LibrarySortMode) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(LibrarySortMode.entries) { mode ->
            FilterChip(
                selected = selected == mode,
                onClick = { onSelect(mode) },
                label = { Text(mode.label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = ZingGoldBright
                )
            )
        }
    }
}
