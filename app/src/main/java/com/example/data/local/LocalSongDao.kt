package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalSongDao {
    @Query("SELECT * FROM local_songs ORDER BY addedEpochMs DESC")
    fun observeAllLocalSongs(): Flow<List<LocalSongEntity>>

    @Query("SELECT * FROM local_songs ORDER BY addedEpochMs DESC")
    suspend fun getAllLocalSongs(): List<LocalSongEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(songs: List<LocalSongEntity>)

    @Query("DELETE FROM local_songs WHERE songId IN (:songIds)")
    suspend fun deleteByIds(songIds: List<String>)

    @Transaction
    suspend fun reconcileCatalog(scanned: List<LocalSongEntity>) {
        val existing = getAllLocalSongs()
        val existingById = existing.associateBy { it.songId }
        val scannedIds = scanned.map { it.songId }.toSet()

        val deletedIds = existing.map { it.songId }.filter { it !in scannedIds }
        deletedIds.chunked(500).forEach { chunk ->
            deleteByIds(chunk)
        }

        val changedOrNew = scanned.filter { item -> existingById[item.songId] != item }
        changedOrNew.chunked(500).forEach { chunk ->
            upsertAll(chunk)
        }
    }
}
