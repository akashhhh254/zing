package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadedSongDao {
    @Query("SELECT * FROM downloaded_songs WHERE userId = :userId ORDER BY downloadedAt DESC")
    fun observeDownloadsForUser(userId: String): Flow<List<DownloadedSongEntity>>

    @Query("SELECT * FROM downloaded_songs WHERE userId = :userId AND status = 'COMPLETED' ORDER BY downloadedAt DESC")
    fun observeCompletedDownloads(userId: String): Flow<List<DownloadedSongEntity>>

    @Query("SELECT * FROM downloaded_songs WHERE songId = :songId AND userId = :userId LIMIT 1")
    suspend fun getDownload(userId: String, songId: String): DownloadedSongEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadedSongEntity)

    @Query("UPDATE downloaded_songs SET progressPercent = :progress, status = :status, errorMessage = :error WHERE songId = :songId AND userId = :userId")
    suspend fun updateProgress(userId: String, songId: String, progress: Int, status: String, error: String = "")

    @Query("UPDATE downloaded_songs SET status = 'FAILED', errorMessage = :reason WHERE userId = :userId AND status = 'DOWNLOADING'")
    suspend fun markStaleDownloadsInterrupted(userId: String, reason: String = "Download interrupted. Tap retry.")

    @Query("DELETE FROM downloaded_songs WHERE songId = :songId AND userId = :userId")
    suspend fun deleteDownload(userId: String, songId: String)

    @Query("DELETE FROM downloaded_songs WHERE userId = :userId AND status != 'COMPLETED'")
    suspend fun clearIncomplete(userId: String)
}
