package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.Song
import com.example.model.SongSource

@Entity(tableName = "downloaded_songs")
data class DownloadedSongEntity(
    @PrimaryKey val songId: String,
    val userId: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val language: String,
    val durationMs: Long,
    val fileFormat: String,
    val fileSizeBytes: Long,
    val localFilePath: String,
    val artworkUrl: String,
    val downloadedAt: Long,
    val status: String, // DOWNLOADING, COMPLETED, FAILED
    val progressPercent: Int,
    val errorMessage: String = ""
) {
    fun toSong(): Song = Song(
        id = songId,
        title = title,
        artist = artist,
        album = album,
        genre = genre,
        language = language,
        durationMs = durationMs,
        fileFormat = fileFormat,
        fileSizeBytes = fileSizeBytes,
        artworkUrl = artworkUrl,
        localFilePath = localFilePath,
        source = SongSource.DOWNLOADED,
        availabilityStatus = if (status == "COMPLETED") "available" else "processing",
        addedEpochMs = downloadedAt
    )
}
