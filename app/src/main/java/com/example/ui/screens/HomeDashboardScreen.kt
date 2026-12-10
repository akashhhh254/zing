package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DownloadedSongEntity
import com.example.data.remote.BackendHealthState
import com.example.model.AlbumSummary
import com.example.model.ArtistSummary
import com.example.model.CatalogSongDto
import com.example.model.LikedSongDto
import com.example.model.RecentlyPlayedDto
import com.example.model.Song
import com.example.model.UserPlaylistDto
import com.example.ui.components.ArtworkTile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.SongRow
import com.example.ui.theme.ZingGold
import com.example.viewmodel.HomeFeedData
import com.example.viewmodel.UiState

@Composable
fun HomeDashboardScreen(
    displayName: String,
    feed: HomeFeedData,
    catalogState: UiState<List<CatalogSongDto>>,
    backendHealth: BackendHealthState,
    recentlyPlayed: List<RecentlyPlayedDto>,
    likedSongs: List<LikedSongDto>,
    likedSongIds: Set<String>,
    playlists: List<UserPlaylistDto>,
    downloadsMap: Map<String, DownloadedSongEntity>,
    currentSongId: String?,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownload: (String) -> Unit,
    onOpenAllSongs: () -> Unit,
    onOpenCloudMusic: () -> Unit,
    onOpenDownloadedSongs: () -> Unit,
    onOpenLocalMusic: () -> Unit,
    onOpenLikedSongs: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String, String) -> Unit,
    onOpenLanguageSearch: (String) -> Unit,
    onOpenGenreSearch: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var selectedQuickFilter by remember { mutableStateOf("All") }
    val quickFilters = listOf("All", "Cloud", "Offline", "Device")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_dashboard_screen"),
        contentPadding = PaddingValues(bottom = 140.dp)
    ) {
        // Editorial Top Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.img_zing_logo_1796882249518),
                        contentDescription = "Zing Music",
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Zing Music",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Welcome, $displayName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(
                        onClick = onOpenProfile,
                        modifier = Modifier.testTag("home_profile_button")
                    ) {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = "User profile")
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                    }
                }
            }
        }

        // Source filter chips
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 10.dp)
            ) {
                items(quickFilters) { filter ->
                    FilterChip(
                        selected = selectedQuickFilter == filter,
                        onClick = {
                            selectedQuickFilter = filter
                            when (filter) {
                                "All" -> onOpenAllSongs()
                                "Cloud" -> onOpenCloudMusic()
                                "Offline" -> onOpenDownloadedSongs()
                                "Device" -> onOpenLocalMusic()
                            }
                        },
                        label = { Text(filter) }
                    )
                }
            }
        }

        // Quick Library Access Strip (Liked Songs & Cloud / All Songs)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickCollectionTile(
                    title = "Liked Songs",
                    subtitle = "${likedSongs.size} tracks",
                    icon = Icons.Rounded.Favorite,
                    accent = MaterialTheme.colorScheme.error,
                    onClick = onOpenLikedSongs,
                    modifier = Modifier.weight(1f)
                )
                QuickCollectionTile(
                    title = "All Songs",
                    subtitle = "${feed.allPlayableSongs.size} tracks",
                    icon = Icons.Rounded.LibraryMusic,
                    accent = ZingGold,
                    onClick = onOpenAllSongs,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Catalog loading / empty / error feedback
        if (catalogState is UiState.Loading && feed.allPlayableSongs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else if (feed.allPlayableSongs.isEmpty()) {
            item {
                val subtitle = when (backendHealth) {
                    is BackendHealthState.NotConfigured ->
                        "Backend URL (ZING_BACKEND_URL) is not configured yet. Deploy the backend folder, add ZING_BACKEND_URL in Google AI Studio Secrets, or listen to Local Music right now."
                    is BackendHealthState.Error ->
                        "${backendHealth.message} You can still scan and play Local Music stored on this device."
                    else ->
                        "Cloud tracks synced from your Zing Music Google Drive folder appear here automatically. You can also scan audio stored on your device."
                }
                EmptyStatePanel(
                    icon = Icons.Rounded.CloudQueue,
                    title = if (backendHealth is BackendHealthState.NotConfigured) "Connect your Zing Music backend" else "Your catalog is ready for music",
                    subtitle = subtitle,
                    actionLabel = "Scan Device Music",
                    onActionClick = onOpenLocalMusic
                )
            }
        }

        // 1. Recently Played
        if (recentlyPlayed.isNotEmpty()) {
            item {
                SectionHeader(title = "Recently Played")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(recentlyPlayed, key = { it.id }) { entry ->
                        val song = feed.allPlayableSongs.firstOrNull { it.id == entry.songId } ?: entry.toSong()
                        SquareTrackCard(
                            title = song.title,
                            subtitle = song.artist,
                            artworkUrl = song.artworkUrl,
                            onClick = { onPlaySong(song, feed.allPlayableSongs) }
                        )
                    }
                }
            }
        }

        // 2. Trending Songs
        if (feed.trendingSongs.isNotEmpty()) {
            item {
                SectionHeader(title = "Trending Songs", actionLabel = "See All", onActionClick = onOpenCloudMusic)
            }
            items(feed.trendingSongs.take(5), key = { "trend_${it.id}" }) { song ->
                SongRow(
                    song = song,
                    isPlaying = currentSongId == song.id,
                    isLiked = likedSongIds.contains(song.id),
                    downloadEntity = downloadsMap[song.id],
                    onPlayClick = { onPlaySong(song, feed.trendingSongs) },
                    onLikeClick = { onToggleLike(song) },
                    onAddToPlaylistClick = { onAddToPlaylist(song) },
                    onDownloadClick = { onDownloadSong(song) },
                    onRemoveDownloadClick = { onRemoveDownload(song.id) },
                    onArtistClick = { onOpenArtist(song.artist) },
                    onAlbumClick = { onOpenAlbum(song.album, song.artist) }
                )
            }
        }

        // 3. Made For You & Recommended Music
        if (feed.recommended.isNotEmpty()) {
            item {
                SectionHeader(title = "Made For You")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(feed.recommended.take(10), key = { "mfy_${it.id}" }) { song ->
                        SquareTrackCard(
                            title = song.title,
                            subtitle = song.artist,
                            artworkUrl = song.artworkUrl,
                            onClick = { onPlaySong(song, feed.recommended) }
                        )
                    }
                }
            }
        }

        // 4. New Music & Recently Added
        if (feed.recentlyAdded.isNotEmpty()) {
            item {
                SectionHeader(title = "New Music & Recently Added", actionLabel = "All", onActionClick = onOpenAllSongs)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(feed.recentlyAdded.take(12), key = { "new_${it.id}" }) { song ->
                        SquareTrackCard(
                            title = song.title,
                            subtitle = if (song.releaseYear > 0) "${song.artist} • ${song.releaseYear}" else song.artist,
                            artworkUrl = song.artworkUrl,
                            onClick = { onPlaySong(song, feed.recentlyAdded) }
                        )
                    }
                }
            }
        }

        // 5. Popular Albums
        if (feed.albums.isNotEmpty()) {
            item {
                SectionHeader(title = "Popular Albums")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(feed.albums.take(12), key = { "alb_${it.name}_${it.artist}" }) { album ->
                        AlbumCard(album = album, onClick = { onOpenAlbum(album.name, album.artist) })
                    }
                }
            }
        }

        // 6. Artists
        if (feed.artists.isNotEmpty()) {
            item {
                SectionHeader(title = "Artists")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(feed.artists.take(12), key = { "art_${it.name}" }) { artist ->
                        ArtistCircleCard(artist = artist, onClick = { onOpenArtist(artist.name) })
                    }
                }
            }
        }

        // 7. Your Playlists
        if (playlists.isNotEmpty()) {
            item {
                SectionHeader(title = "Your Playlists")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(playlists, key = { "pl_${it.id}" }) { playlist ->
                        Surface(
                            modifier = Modifier
                                .width(156.dp)
                                .clickable { onOpenPlaylist(playlist.id) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${playlist.songCount} songs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // 8. Recommended Music List
        if (feed.recommended.size > 2) {
            item {
                SectionHeader(title = "Recommended Music")
            }
            items(feed.recommended.take(5), key = { "rec_${it.id}" }) { song ->
                SongRow(
                    song = song,
                    isPlaying = currentSongId == song.id,
                    isLiked = likedSongIds.contains(song.id),
                    downloadEntity = downloadsMap[song.id],
                    onPlayClick = { onPlaySong(song, feed.recommended) },
                    onLikeClick = { onToggleLike(song) },
                    onAddToPlaylistClick = { onAddToPlaylist(song) },
                    onDownloadClick = { onDownloadSong(song) },
                    onRemoveDownloadClick = { onRemoveDownload(song.id) }
                )
            }
        }

        // 9. Music by Language
        if (feed.languages.isNotEmpty()) {
            item {
                SectionHeader(title = "Music by Language")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(feed.languages.entries.toList(), key = { "lang_${it.key}" }) { (lang, list) ->
                        CategoryPillCard(
                            title = lang,
                            count = list.size,
                            onClick = { onOpenLanguageSearch(lang) }
                        )
                    }
                }
            }
        }

        // 10. Music by Genre
        if (feed.genres.isNotEmpty()) {
            item {
                SectionHeader(title = "Music by Genre")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(feed.genres.entries.toList(), key = { "gen_${it.key}" }) { (genre, list) ->
                        CategoryPillCard(
                            title = genre,
                            count = list.size,
                            onClick = { onOpenGenreSearch(genre) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickCollectionTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(64.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SquareTrackCard(
    title: String,
    subtitle: String,
    artworkUrl: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(142.dp)
            .clickable(onClick = onClick)
    ) {
        Box {
            ArtworkTile(
                artworkUrl = artworkUrl,
                title = title,
                size = 142.dp,
                cornerRadius = 14.dp
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play $title",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AlbumCard(album: AlbumSummary, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(142.dp)
            .clickable(onClick = onClick)
    ) {
        ArtworkTile(
            artworkUrl = album.artworkUrl,
            title = album.name,
            size = 142.dp,
            cornerRadius = 14.dp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${album.artist} • ${album.songCount} tracks",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ArtistCircleCard(artist: ArtistSummary, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(116.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ArtworkTile(
            artworkUrl = artist.artworkUrl,
            title = artist.name,
            size = 104.dp,
            cornerRadius = 52.dp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = artist.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${artist.songCount} tracks",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CategoryPillCard(
    title: String,
    count: Int,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(136.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "$count tracks",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
