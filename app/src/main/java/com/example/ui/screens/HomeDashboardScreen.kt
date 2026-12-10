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
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DownloadedSongEntity
import com.example.data.remote.BackendErrorKind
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
import com.example.ui.components.ErrorStatePanel
import com.example.ui.components.LoadingSkeletonList
import com.example.ui.components.SectionHeader
import com.example.ui.components.SongRow
import com.example.ui.components.ZingBrandLogo
import com.example.ui.theme.ZingBrushes
import com.example.ui.theme.ZingCrimson
import com.example.ui.theme.ZingEmerald
import com.example.ui.theme.ZingGold
import com.example.ui.theme.ZingGoldBright
import com.example.ui.theme.ZingObsidian
import com.example.ui.theme.ZingSurfaceElevated
import com.example.viewmodel.HomeFeedData
import com.example.viewmodel.UiState
import java.util.Calendar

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
    onOpenSearch: () -> Unit,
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
    onOpenSettings: () -> Unit,
    onRefreshBackend: () -> Unit
) {
    var selectedQuickFilter by remember { mutableStateOf("All") }
    val quickFilters = listOf("All", "Cloud", "Offline", "Device")
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_dashboard_screen"),
        contentPadding = PaddingValues(bottom = 148.dp)
    ) {
        // Luxury Studio Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    ZingBrandLogo(size = 42.dp, cornerRadius = 12.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = greeting.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = ZingGold
                        )
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onOpenProfile,
                        modifier = Modifier.testTag("home_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "User profile",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Elevated Search Pill Bar
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .clickable(onClick = onOpenSearch)
                    .testTag("home_search_pill"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = ZingGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Search songs, artists, albums, languages...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Source Filter Chips
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(quickFilters) { filter ->
                    val selected = selectedQuickFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedQuickFilter = filter
                            when (filter) {
                                "All" -> onOpenAllSongs()
                                "Cloud" -> onOpenCloudMusic()
                                "Offline" -> onOpenDownloadedSongs()
                                "Device" -> onOpenLocalMusic()
                            }
                        },
                        label = { Text(filter) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = ZingGoldBright
                        )
                    )
                }
            }
        }

        // Acoustic Hero Showcase Card
        item {
            HeroShowcaseCard(
                totalSongs = feed.allPlayableSongs.size,
                cloudCount = feed.cloudSongs.size,
                offlineCount = feed.downloadedSongs.size,
                hasPlayable = feed.allPlayableSongs.isNotEmpty(),
                onPlayQuickMix = {
                    val pool = feed.trendingSongs.ifEmpty { feed.allPlayableSongs }
                    if (pool.isNotEmpty()) {
                        onPlaySong(pool.first(), pool)
                    } else {
                        onOpenLocalMusic()
                    }
                },
                onShuffleMix = {
                    val pool = feed.allPlayableSongs.shuffled()
                    if (pool.isNotEmpty()) {
                        onPlaySong(pool.first(), pool)
                    } else {
                        onOpenLocalMusic()
                    }
                }
            )
        }

        // Quick Library Access Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickCollectionTile(
                    title = "Liked",
                    subtitle = "${likedSongs.size} tracks",
                    icon = Icons.Rounded.Favorite,
                    accent = ZingCrimson,
                    onClick = onOpenLikedSongs,
                    modifier = Modifier.weight(1f)
                )
                QuickCollectionTile(
                    title = "Offline",
                    subtitle = "${feed.downloadedSongs.size} saved",
                    icon = Icons.Rounded.CloudDone,
                    accent = ZingEmerald,
                    onClick = onOpenDownloadedSongs,
                    modifier = Modifier.weight(1f)
                )
                QuickCollectionTile(
                    title = "Library",
                    subtitle = "${feed.allPlayableSongs.size} all",
                    icon = Icons.Rounded.LibraryMusic,
                    accent = ZingGold,
                    onClick = onOpenAllSongs,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Cloud status & loading skeleton
        when {
            catalogState is UiState.Loading && feed.allPlayableSongs.isEmpty() -> {
                item {
                    LoadingSkeletonList(count = 5)
                }
            }
            catalogState is UiState.Error && feed.allPlayableSongs.isEmpty() -> {
                item {
                    ErrorStatePanel(
                        title = "Catalog sync paused",
                        message = catalogState.message,
                        onRetry = onRefreshBackend
                    )
                }
            }
        }

        if (feed.cloudSongs.isEmpty() && catalogState !is UiState.Loading) {
            item {
                BackendCloudBanner(
                    backendHealth = backendHealth,
                    onOpenLocalMusic = onOpenLocalMusic,
                    onOpenSettings = onOpenSettings,
                    onRefreshBackend = onRefreshBackend
                )
            }
        }

        if (feed.allPlayableSongs.isEmpty() && catalogState !is UiState.Loading) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.CloudQueue,
                    title = "Start listening right away",
                    subtitle = "Play songs stored on your device or connect your Google Drive music folder in Settings.",
                    actionLabel = "Scan Device Music",
                    onActionClick = onOpenLocalMusic,
                    secondaryActionLabel = "Cloud Settings",
                    onSecondaryActionClick = onOpenSettings
                )
            }
        }

        // 1. Recently Played
        if (recentlyPlayed.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recently Played",
                    subtitle = "Jump back into your latest sessions"
                )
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
                            isPlaying = currentSongId == song.id,
                            onClick = { onPlaySong(song, feed.allPlayableSongs) }
                        )
                    }
                }
            }
        }

        // 2. Trending Songs
        if (feed.trendingSongs.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                SectionHeader(
                    title = "Trending Now",
                    subtitle = "Most played across Zing Cloud",
                    actionLabel = "See All",
                    onActionClick = onOpenCloudMusic
                )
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

        // 3. Made For You
        if (feed.recommended.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                SectionHeader(
                    title = "Made For You",
                    subtitle = "Tailored from your listening taste"
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(feed.recommended.take(10), key = { "mfy_${it.id}" }) { song ->
                        SquareTrackCard(
                            title = song.title,
                            subtitle = song.artist,
                            artworkUrl = song.artworkUrl,
                            isPlaying = currentSongId == song.id,
                            onClick = { onPlaySong(song, feed.recommended) }
                        )
                    }
                }
            }
        }

        // 4. New Music & Recently Added
        if (feed.recentlyAdded.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                SectionHeader(
                    title = "New Releases",
                    subtitle = "Fresh additions to your library",
                    actionLabel = "All",
                    onActionClick = onOpenAllSongs
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(feed.recentlyAdded.take(12), key = { "new_${it.id}" }) { song ->
                        SquareTrackCard(
                            title = song.title,
                            subtitle = if (song.releaseYear > 0) "${song.artist} • ${song.releaseYear}" else song.artist,
                            artworkUrl = song.artworkUrl,
                            isPlaying = currentSongId == song.id,
                            onClick = { onPlaySong(song, feed.recentlyAdded) }
                        )
                    }
                }
            }
        }

        // 5. Popular Albums
        if (feed.albums.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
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
                Spacer(Modifier.height(6.dp))
                SectionHeader(title = "Featured Artists")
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
                Spacer(Modifier.height(6.dp))
                SectionHeader(title = "Your Playlists")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(playlists, key = { "pl_${it.id}" }) { playlist ->
                        Surface(
                            modifier = Modifier
                                .width(164.dp)
                                .clickable { onOpenPlaylist(playlist.id) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.QueueMusic,
                                        contentDescription = null,
                                        tint = ZingGold
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${playlist.songCount} tracks",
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
                Spacer(Modifier.height(6.dp))
                SectionHeader(title = "Recommended Tracks")
            }
            items(feed.recommended.take(6), key = { "rec_${it.id}" }) { song ->
                SongRow(
                    song = song,
                    isPlaying = currentSongId == song.id,
                    isLiked = likedSongIds.contains(song.id),
                    downloadEntity = downloadsMap[song.id],
                    onPlayClick = { onPlaySong(song, feed.recommended) },
                    onLikeClick = { onToggleLike(song) },
                    onAddToPlaylistClick = { onAddToPlaylist(song) },
                    onDownloadClick = { onDownloadSong(song) },
                    onRemoveDownloadClick = { onRemoveDownload(song.id) },
                    onArtistClick = { onOpenArtist(song.artist) },
                    onAlbumClick = { onOpenAlbum(song.album, song.artist) }
                )
            }
        }

        // 9. Music by Language
        if (feed.languages.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                SectionHeader(title = "Browse by Language")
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
                Spacer(Modifier.height(6.dp))
                SectionHeader(title = "Browse by Genre")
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
private fun HeroShowcaseCard(
    totalSongs: Int,
    cloudCount: Int,
    offlineCount: Int,
    hasPlayable: Boolean,
    onPlayQuickMix: () -> Unit,
    onShuffleMix: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        shape = RoundedCornerShape(20.dp),
        color = ZingSurfaceElevated,
        border = BorderStroke(0.75.dp, ZingGold.copy(alpha = 0.28f))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_zing_hero_wave_1796888011534),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.32f)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                ZingObsidian.copy(alpha = 0.92f),
                                ZingObsidian.copy(alpha = 0.72f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Text(
                    text = "ZING STUDIO SESSION",
                    style = MaterialTheme.typography.labelSmall,
                    color = ZingGoldBright
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (hasPlayable) "Your Personal Soundstage" else "Ready for Your Music",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "$totalSongs playable • $cloudCount cloud • $offlineCount offline",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onPlayQuickMix,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = ZingObsidian
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("home_hero_play_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (hasPlayable) "Play Mix" else "Local Music", fontWeight = FontWeight.Bold)
                    }
                    if (hasPlayable) {
                        OutlinedButton(
                            onClick = onShuffleMix,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.75.dp, ZingGold.copy(alpha = 0.5f)),
                            modifier = Modifier.testTag("home_hero_shuffle_button")
                        ) {
                            Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(16.dp), tint = ZingGoldBright)
                            Spacer(Modifier.width(6.dp))
                            Text("Shuffle", color = ZingGoldBright)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackendCloudBanner(
    backendHealth: BackendHealthState,
    onOpenLocalMusic: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefreshBackend: () -> Unit
) {
    val (title, subtitle, showRetry) = when (backendHealth) {
        is BackendHealthState.NotConfigured -> Triple(
            "Music Cloud Not Connected",
            "Connect your cloud music library in Settings to stream from Google Drive. Device audio is ready to play now.",
            false
        )
        is BackendHealthState.Checking -> Triple(
            "Connecting to Zing Cloud...",
            "Checking your Google Drive music library status.",
            false
        )
        is BackendHealthState.Connected -> {
            if (backendHealth.needsReconnect) {
                Triple(
                    "Reconnect Google Drive",
                    "Your Google Drive permission expired or was revoked. Open Settings to reconnect your account.",
                    true
                )
            } else if (!backendHealth.driveCredentialsConfigured) {
                val hint = if (backendHealth.oauthClientConfigured) {
                    "Music Cloud is ready. Open Settings and tap Connect Google Drive to link your personal library."
                } else {
                    "Music Cloud is online and waiting for Google Drive connection setup."
                }
                Triple("Connect Your Google Drive", hint, true)
            } else if (!backendHealth.driveFolderConfigured) {
                Triple(
                    "Choose Your Music Folder",
                    "Google Drive is linked${backendHealth.driveConnectedEmail.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""}. Select your music folder in Settings.",
                    true
                )
            } else {
                Triple(
                    "Cloud Connected • ${backendHealth.totalTracks} Tracks",
                    "Linked to ${backendHealth.driveFolderName.ifBlank { "Google Drive" }}. Open Settings to sync new songs.",
                    true
                )
            }
        }
        is BackendHealthState.Error -> {
            val heading = when (backendHealth.errorKind) {
                BackendErrorKind.NO_INTERNET -> "Offline Mode"
                BackendErrorKind.AUTHENTICATION_FAILED -> "Session Check Needed"
                BackendErrorKind.DRIVE_AUTHORIZATION_REQUIRED -> "Google Drive Connection Needed"
                BackendErrorKind.SYNCHRONIZATION_ERROR -> "Library Sync Paused"
                BackendErrorKind.SERVER_UNAVAILABLE -> "Music Cloud Unavailable"
            }
            Triple(heading, backendHealth.message, true)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, ZingGold.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (backendHealth is BackendHealthState.Error) Icons.Rounded.CloudOff else Icons.Rounded.CloudQueue,
                    contentDescription = null,
                    tint = ZingGold,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.height(6.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showRetry) {
                    OutlinedButton(onClick = onRefreshBackend) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Refresh")
                    }
                }
                OutlinedButton(onClick = onOpenSettings) {
                    Text("Cloud Settings")
                }
                OutlinedButton(onClick = onOpenLocalMusic) {
                    Text("Device Audio")
                }
            }
        }
    }
}

@Composable
private fun QuickCollectionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(68.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SquareTrackCard(
    title: String,
    subtitle: String,
    artworkUrl: String,
    isPlaying: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(146.dp)
            .clickable(onClick = onClick)
    ) {
        Box {
            ArtworkTile(
                artworkUrl = artworkUrl,
                title = title,
                size = 146.dp,
                cornerRadius = 16.dp,
                isPlaying = isPlaying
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
            color = if (isPlaying) ZingGoldBright else MaterialTheme.colorScheme.onBackground,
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
            .width(146.dp)
            .clickable(onClick = onClick)
    ) {
        ArtworkTile(
            artworkUrl = album.artworkUrl,
            title = album.name,
            size = 146.dp,
            cornerRadius = 16.dp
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
            .width(142.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .background(ZingBrushes.heroCardGradient)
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
                color = ZingGold
            )
        }
    }
}
