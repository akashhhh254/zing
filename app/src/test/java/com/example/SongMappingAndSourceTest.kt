package com.example

import com.example.data.local.DownloadedSongEntity
import com.example.data.local.LocalSongEntity
import com.example.model.CatalogSongDto
import com.example.model.LikedSongDto
import com.example.model.SongSource
import org.junit.Assert.assertEquals
import org.junit.Test

class SongMappingAndSourceTest {

    @Test
    fun `CatalogSongDto promotes to DOWNLOADED only when local file path exists`() {
        val dto = CatalogSongDto(
            id = "drv_abc123",
            driveFileId = "abc123",
            title = "",
            artist = "",
            album = "",
            genre = "Indie",
            language = "Hindi"
        )

        val cloudOnly = dto.toDomain(isDownloaded = true, localFilePath = "")
        assertEquals(SongSource.CLOUD, cloudOnly.source)
        assertEquals("Untitled Track", cloudOnly.title)
        assertEquals("Unknown Artist", cloudOnly.artist)
        assertEquals("Single", cloudOnly.album)

        val offline = dto.toDomain(isDownloaded = true, localFilePath = "/data/user/0/app/files/offline_music/drv_abc123.mp3")
        assertEquals(SongSource.DOWNLOADED, offline.source)
    }

    @Test
    fun `LocalSongEntity maps to LOCAL source preserving MediaStore fields`() {
        val entity = LocalSongEntity(
            songId = "local_42",
            mediaStoreId = 42L,
            title = "Morning Raga",
            artist = "Studio",
            album = "Acoustic",
            genre = "Classical",
            language = "Instrumental",
            durationMs = 210_000L,
            fileFormat = "flac",
            fileSizeBytes = 12_000_000L,
            releaseYear = 2024,
            artworkUrl = "content://media/external/audio/albumart/9",
            localUri = "content://media/external/audio/media/42",
            localFilePath = "/storage/emulated/0/Music/Morning.flac",
            folderName = "Music",
            addedEpochMs = 1_700_000_000_000L,
            dateModifiedSec = 1_700_000_100L
        )
        val song = entity.toSong()
        assertEquals(SongSource.LOCAL, song.source)
        assertEquals("local_42", song.id)
        assertEquals("flac", song.fileFormat)
        assertEquals("available", song.availabilityStatus)
    }

    @Test
    fun `DownloadedSongEntity and LikedSongDto map availability and fallback source safely`() {
        val completed = DownloadedSongEntity(
            songId = "drv_1",
            userId = "u1",
            title = "Track",
            artist = "Artist",
            album = "Album",
            genre = "Pop",
            language = "English",
            durationMs = 180_000L,
            fileFormat = "mp3",
            fileSizeBytes = 5_000_000L,
            localFilePath = "/offline/drv_1.mp3",
            artworkUrl = "",
            downloadedAt = 100L,
            status = "COMPLETED",
            progressPercent = 100
        )
        assertEquals("available", completed.toSong().availabilityStatus)
        assertEquals(SongSource.DOWNLOADED, completed.toSong().source)

        val failed = completed.copy(status = "FAILED", errorMessage = "Interrupted")
        assertEquals("processing", failed.toSong().availabilityStatus)

        val likedUnknownSource = LikedSongDto(
            id = "u1_drv_1",
            userId = "u1",
            songId = "drv_1",
            title = "Track",
            sourceType = "UNKNOWN_FUTURE_SOURCE"
        )
        assertEquals(SongSource.CLOUD, likedUnknownSource.toSong().source)
    }
}
