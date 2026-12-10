package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DownloadedSongEntity
import com.example.model.SearchHistoryDto
import com.example.model.Song
import com.example.model.UserPlaylistDto
import com.example.ui.components.ArtworkTile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.SongRow
import com.example.viewmodel.HomeFeedData

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    query: String,
    feed: HomeFeedData,
    searchHistory: List<SearchHistoryDto>,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenSearchResults: (String) -> Unit
) {
    val defaultLanguages = listOf(
        "Hindi", "Punjabi", "English", "Marathi", "Gujarati",
        "Tamil", "Telugu", "Malayalam", "Kannada", "Haryanvi",
        "Rajasthani", "Bengali"
    )
    val availableLanguages = (feed.languages.keys + defaultLanguages).distinct()
    val availableGenres = feed.genres.keys.toList()

    val suggestions = if (query.isNotBlank()) {
        feed.allPlayableSongs
            .filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.artist.contains(query, ignoreCase = true) ||
                    it.album.contains(query, ignoreCase = true) ||
                    it.language.contains(query, ignoreCase = true) ||
                    it.genre.contains(query, ignoreCase = true)
            }
            .take(6)
    } else {
        emptyList()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("search_screen"),
        contentPadding = PaddingValues(bottom = 140.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text("Search", style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Songs, artists, albums, languages, genres...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            onSubmitSearch(query)
                            onOpenSearchResults(query)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_input")
                )
            }
        }

        // Live suggestions while typing
        if (suggestions.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Suggestions",
                    actionLabel = "All Results",
                    onActionClick = {
                        onSubmitSearch(query)
                        onOpenSearchResults(query)
                    }
                )
            }
            items(suggestions, key = { "sug_${it.id}" }) { song ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSubmitSearch(song.title)
                            onOpenSearchResults(song.title)
                        }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(song.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${song.artist} • ${song.language}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else if (query.isNotBlank()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSubmitSearch(query)
                            onOpenSearchResults(query)
                        }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text("Search catalog for \"$query\"", color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Recent searches
        if (searchHistory.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recent Searches",
                    actionLabel = "Clear",
                    onActionClick = onClearHistory
                )
            }
            items(searchHistory, key = { it.id }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onQueryChange(item.query)
                            onOpenSearchResults(item.query)
                        }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(12.dp))
                    Text(item.query, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        // Browse by Language
        item {
            SectionHeader(title = "Browse by Language")
            FlowRow(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableLanguages.forEach { lang ->
                    val count = feed.languages[lang]?.size ?: 0
                    AssistChip(
                        onClick = {
                            onQueryChange(lang)
                            onSubmitSearch(lang)
                            onOpenSearchResults(lang)
                        },
                        label = { Text(if (count > 0) "$lang ($count)" else lang) }
                    )
                }
            }
        }

        // Browse by Genre
        if (availableGenres.isNotEmpty()) {
            item {
                Spacer(Modifier.height(10.dp))
                SectionHeader(title = "Browse by Genre")
                FlowRow(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableGenres.forEach { genre ->
                        val count = feed.genres[genre]?.size ?: 0
                        AssistChip(
                            onClick = {
                                onQueryChange(genre)
                                onSubmitSearch(genre)
                                onOpenSearchResults(genre)
                            },
                            label = { Text("$genre ($count)") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SearchResultsScreen(
    initialQuery: String,
    query: String,
    feed: HomeFeedData,
    playlists: List<UserPlaylistDto>,
    likedSongIds: Set<String>,
    downloadsMap: Map<String, DownloadedSongEntity>,
    currentSongId: String?,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onRemoveDownload: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String, String) -> Unit,
    onOpenPlaylist: (String) -> Unit
) {
    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank() && query != initialQuery) {
            onQueryChange(initialQuery)
        }
    }

    val term = query.ifBlank { initialQuery }.trim()
    val matchingSongs = feed.allPlayableSongs.filter {
        term.isBlank() ||
            it.title.contains(term, ignoreCase = true) ||
            it.artist.contains(term, ignoreCase = true) ||
            it.album.contains(term, ignoreCase = true) ||
            it.genre.contains(term, ignoreCase = true) ||
            it.language.contains(term, ignoreCase = true)
    }
    val matchingArtists = feed.artists.filter { it.name.contains(term, ignoreCase = true) }
    val matchingAlbums = feed.albums.filter {
        it.name.contains(term, ignoreCase = true) || it.artist.contains(term, ignoreCase = true)
    }
    val matchingPlaylists = playlists.filter { it.name.contains(term, ignoreCase = true) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("search_results_screen"),
        contentPadding = PaddingValues(bottom = 140.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Filter results...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (matchingSongs.isEmpty() && matchingArtists.isEmpty() && matchingAlbums.isEmpty() && matchingPlaylists.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Search,
                    title = "No matching music found",
                    subtitle = "No catalog or device tracks matched \"$term\". Try searching another song, artist, language, or genre."
                )
            }
        }

        if (matchingArtists.isNotEmpty()) {
            item {
                SectionHeader(title = "Artists")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(matchingArtists, key = { "res_art_${it.name}" }) { artist ->
                        Surface(
                            modifier = Modifier.clickable { onOpenArtist(artist.name) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ArtworkTile(artist.artworkUrl, artist.name, size = 40.dp, cornerRadius = 20.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(artist.name, style = MaterialTheme.typography.titleSmall)
                                    Text("${artist.songCount} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (matchingAlbums.isNotEmpty()) {
            item {
                SectionHeader(title = "Albums")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(matchingAlbums, key = { "res_alb_${it.name}_${it.artist}" }) { album ->
                        Surface(
                            modifier = Modifier.clickable { onOpenAlbum(album.name, album.artist) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ArtworkTile(album.artworkUrl, album.name, size = 44.dp, cornerRadius = 8.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(album.name, style = MaterialTheme.typography.titleSmall)
                                    Text(album.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (matchingPlaylists.isNotEmpty()) {
            item {
                SectionHeader(title = "Your Playlists")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(matchingPlaylists, key = { "res_pl_${it.id}" }) { pl ->
                        AssistChip(onClick = { onOpenPlaylist(pl.id) }, label = { Text(pl.name) })
                    }
                }
            }
        }

        if (matchingSongs.isNotEmpty()) {
            item {
                SectionHeader(title = "Songs (${matchingSongs.size})")
            }
            items(matchingSongs, key = { "res_song_${it.id}" }) { song ->
                SongRow(
                    song = song,
                    isPlaying = currentSongId == song.id,
                    isLiked = likedSongIds.contains(song.id),
                    downloadEntity = downloadsMap[song.id],
                    onPlayClick = { onPlaySong(song, matchingSongs) },
                    onLikeClick = { onToggleLike(song) },
                    onAddToPlaylistClick = { onAddToPlaylist(song) },
                    onDownloadClick = { onDownloadSong(song) },
                    onRemoveDownloadClick = { onRemoveDownload(song.id) },
                    onArtistClick = { onOpenArtist(song.artist) },
                    onAlbumClick = { onOpenAlbum(song.album, song.artist) }
                )
            }
        }
    }
}
