package com.example.data.local

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class LocalAudioScanner(private val context: Context) {

    suspend fun scanDeviceAudioEntities(): List<LocalSongEntity> = withContext(Dispatchers.IO) {
        val songsByKey = LinkedHashMap<String, LocalSongEntity>()
        val seenIds = HashSet<Long>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATA)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.YEAR)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
                add(MediaStore.Audio.Media.IS_PENDING)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val modCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val yearCol = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                val pendingCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.IS_PENDING)
                } else -1

                while (cursor.moveToNext()) {
                    if (pendingCol >= 0 && cursor.getInt(pendingCol) != 0) continue

                    val mediaId = cursor.getLong(idCol)
                    if (!seenIds.add(mediaId)) continue

                    val durationMs = cursor.getLong(durationCol)
                    if (durationMs < 3000L) continue

                    val filePath = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
                    val sizeBytes = cursor.getLong(sizeCol)
                    if (sizeBytes <= 0L) continue

                    val title = cursor.getString(titleCol)?.trim().takeUnless { it.isNullOrBlank() } ?: "Local Track"
                    val rawArtist = cursor.getString(artistCol)?.trim()
                    val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") "Unknown Artist" else rawArtist
                    val rawAlbum = cursor.getString(albumCol)?.trim()
                    val album = if (rawAlbum.isNullOrBlank() || rawAlbum == "<unknown>") "Device Audio" else rawAlbum
                    val albumId = cursor.getLong(albumIdCol)
                    val relPath = if (relPathCol >= 0) cursor.getString(relPathCol).orEmpty() else ""
                    val year = if (yearCol >= 0) cursor.getInt(yearCol).coerceAtLeast(0) else 0
                    val dateAdded = cursor.getLong(dateCol) * 1000L
                    val dateMod = if (modCol >= 0) cursor.getLong(modCol) else 0L
                    val mime = cursor.getString(mimeCol) ?: "audio/mpeg"

                    val contentUri = ContentUris.withAppendedId(collection, mediaId)
                    val albumArtUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    )
                    val folderName = when {
                        filePath.isNotBlank() -> File(filePath).parentFile?.name ?: "Device Storage"
                        relPath.isNotBlank() -> relPath.trimEnd('/').substringAfterLast('/').ifBlank { "Device Storage" }
                        else -> "Device Storage"
                    }
                    val format = mime.substringAfter("/", "mp3")
                    val dedupKey = if (filePath.isNotBlank()) filePath.lowercase() else "id_$mediaId"

                    if (!songsByKey.containsKey(dedupKey)) {
                        songsByKey[dedupKey] = LocalSongEntity(
                            songId = "local_$mediaId",
                            mediaStoreId = mediaId,
                            title = title,
                            artist = artist,
                            album = album,
                            genre = "Device Audio",
                            language = detectLocalLanguage("$title $artist $album $folderName"),
                            durationMs = durationMs,
                            fileFormat = format,
                            fileSizeBytes = sizeBytes,
                            releaseYear = year,
                            artworkUrl = albumArtUri.toString(),
                            localUri = contentUri.toString(),
                            localFilePath = filePath,
                            folderName = folderName,
                            addedEpochMs = dateAdded,
                            dateModifiedSec = dateMod
                        )
                    }
                }
            }
        } catch (se: SecurityException) {
            Log.w(TAG, "Audio permission not granted yet: ${se.message}")
            return@withContext emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "MediaStore audio scan failed", e)
            return@withContext emptyList()
        }

        songsByKey.values.toList()
    }

    private fun detectLocalLanguage(hint: String): String {
        val lower = hint.lowercase()
        val langs = listOf(
            "Hindi", "Punjabi", "English", "Marathi", "Gujarati",
            "Tamil", "Telugu", "Malayalam", "Kannada", "Haryanvi",
            "Rajasthani", "Bengali"
        )
        return langs.firstOrNull { lower.contains(it.lowercase()) } ?: "Local"
    }

    private companion object {
        const val TAG = "LocalAudioScanner"
    }
}
