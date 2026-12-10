package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SongSource {
    CLOUD,
    DOWNLOADED,
    LOCAL
}

enum class AudioQuality(val label: String, val bitrateLabel: String) {
    HIGH("High (320 kbps / Lossless)", "320 kbps"),
    STANDARD("Standard (160 kbps)", "160 kbps"),
    DATA_SAVER("Data Saver (96 kbps)", "96 kbps")
}

enum class ThemeMode(val label: String) {
    DARK("Elegant Dark"),
    LIGHT("Clean Light"),
    SYSTEM("Match System")
}

enum class RepeatModeState {
    OFF,
    ALL,
    ONE
}

data class Song(
    val id: String,
    val driveFileId: String = "",
    val title: String,
    val artist: String,
    val album: String,
    val genre: String = "Music",
    val language: String = "Other",
    val durationMs: Long = 0L,
    val fileFormat: String = "mp3",
    val fileSizeBytes: Long = 0L,
    val releaseYear: Int = 0,
    val artworkUrl: String = "",
    val localUri: String = "",
    val localFilePath: String = "",
    val folderName: String = "",
    val lyricsId: String = "",
    val source: SongSource = SongSource.CLOUD,
    val availabilityStatus: String = "available",
    val metadataStatus: String = "verified",
    val playCount: Long = 0L,
    val trendingScore: Long = 0L,
    val downloadAllowed: Boolean = true,
    val addedEpochMs: Long = 0L
)

// --- FIRESTORE DATA MODELS (Code-to-Rules Parity) ---

@Keep
@IgnoreExtraProperties
data class CatalogSongDto(
    @DocumentId val id: String = "",
    val driveFileId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val genre: String = "Music",
    val language: String = "Other",
    val durationMs: Long = 0L,
    val fileFormat: String = "mp3",
    val fileSizeBytes: Long = 0L,
    val releaseYear: Long = 0L,
    val artworkUrl: String = "",
    val lyricsId: String = "",
    val availabilityStatus: String = "available",
    val metadataStatus: String = "auto",
    val playCount: Long = 0L,
    val trendingScore: Long = 0L,
    val downloadAllowed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(isDownloaded: Boolean = false, localFilePath: String = ""): Song = Song(
        id = id,
        driveFileId = driveFileId,
        title = title.ifBlank { "Untitled Track" },
        artist = artist.ifBlank { "Unknown Artist" },
        album = album.ifBlank { "Single" },
        genre = genre.ifBlank { "Music" },
        language = language.ifBlank { "Other" },
        durationMs = durationMs,
        fileFormat = fileFormat,
        fileSizeBytes = fileSizeBytes,
        releaseYear = releaseYear.toInt(),
        artworkUrl = artworkUrl,
        localFilePath = localFilePath,
        lyricsId = lyricsId,
        source = if (isDownloaded && localFilePath.isNotBlank()) SongSource.DOWNLOADED else SongSource.CLOUD,
        availabilityStatus = availabilityStatus,
        metadataStatus = metadataStatus,
        playCount = playCount,
        trendingScore = trendingScore,
        downloadAllowed = downloadAllowed,
        addedEpochMs = createdAt?.toDate()?.time ?: 0L
    )
}

@Keep
@IgnoreExtraProperties
data class SongLyricsDto(
    @DocumentId val id: String = "",
    val songId: String = "",
    val lrcContent: String = "",
    val language: String = "Other",
    val hasWordTiming: Boolean = false,
    val available: Boolean = false,
    val sourceAttribution: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfileDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val preferredQuality: String = AudioQuality.HIGH.name,
    val streamOnWifiOnly: Boolean = false,
    val downloadOnWifiOnly: Boolean = true,
    val themeMode: String = ThemeMode.DARK.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LikedSongDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val songId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artworkUrl: String = "",
    val durationMs: Long = 0L,
    val sourceType: String = SongSource.CLOUD.name,
    @ServerTimestamp val likedAt: Timestamp? = null
) {
    fun toSong(): Song = Song(
        id = songId.ifBlank { id },
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
        durationMs = durationMs,
        source = SongSource.entries.firstOrNull { it.name == sourceType } ?: SongSource.CLOUD
    )
}

@Keep
@IgnoreExtraProperties
data class UserPlaylistDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val coverUrl: String = "",
    val songCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlaylistTrackDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val playlistId: String = "",
    val songId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artworkUrl: String = "",
    val durationMs: Long = 0L,
    val sourceType: String = SongSource.CLOUD.name,
    val orderIndex: Long = 0L,
    @ServerTimestamp val addedAt: Timestamp? = null
) {
    fun toSong(): Song = Song(
        id = songId,
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
        durationMs = durationMs,
        source = SongSource.entries.firstOrNull { it.name == sourceType } ?: SongSource.CLOUD
    )
}

@Keep
@IgnoreExtraProperties
data class RecentlyPlayedDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val songId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artworkUrl: String = "",
    val durationMs: Long = 0L,
    val sourceType: String = SongSource.CLOUD.name,
    @ServerTimestamp val playedAt: Timestamp? = null
) {
    fun toSong(): Song = Song(
        id = songId,
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
        durationMs = durationMs,
        source = SongSource.entries.firstOrNull { it.name == sourceType } ?: SongSource.CLOUD
    )
}

@Keep
@IgnoreExtraProperties
data class SearchHistoryDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val query: String = "",
    @ServerTimestamp val searchedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncStatusDto(
    @DocumentId val id: String = "",
    val status: String = "idle",
    val totalTracks: Long = 0L,
    val lastProcessedCount: Long = 0L,
    val lastError: String = "",
    @ServerTimestamp val lastSyncedAt: Timestamp? = null
)

data class StorageStats(
    val downloadedCount: Int = 0,
    val downloadedBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val freeDeviceBytes: Long = 0L
)

data class ArtistSummary(
    val name: String,
    val songCount: Int,
    val artworkUrl: String
)

data class AlbumSummary(
    val name: String,
    val artist: String,
    val songCount: Int,
    val artworkUrl: String
)
