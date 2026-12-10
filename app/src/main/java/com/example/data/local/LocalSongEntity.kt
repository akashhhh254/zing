package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.Song
import com.example.model.SongSource

@Entity(tableName = "local_songs")
data class LocalSongEntity(
    @PrimaryKey val songId: String,
    val mediaStoreId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val language: String,
    val durationMs: Long,
    val fileFormat: String,
    val fileSizeBytes: Long,
    val releaseYear: Int,
    val artworkUrl: String,
    val localUri: String,
    val localFilePath: String,
    val folderName: String,
    val addedEpochMs: Long,
    val dateModifiedSec: Long = 0L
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
        releaseYear = releaseYear,
        artworkUrl = artworkUrl,
        localUri = localUri,
        localFilePath = localFilePath,
        folderName = folderName,
        source = SongSource.LOCAL,
        availabilityStatus = "available",
        addedEpochMs = addedEpochMs
    )
}
