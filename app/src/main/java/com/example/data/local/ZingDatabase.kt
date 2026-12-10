package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DownloadedSongEntity::class, LocalSongEntity::class],
    version = 2,
    exportSchema = false
)
abstract class ZingDatabase : RoomDatabase() {
    abstract fun downloadedSongDao(): DownloadedSongDao
    abstract fun localSongDao(): LocalSongDao

    companion object {
        @Volatile
        private var INSTANCE: ZingDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `local_songs` (
                        `songId` TEXT NOT NULL,
                        `mediaStoreId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `album` TEXT NOT NULL,
                        `genre` TEXT NOT NULL,
                        `language` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `fileFormat` TEXT NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `releaseYear` INTEGER NOT NULL,
                        `artworkUrl` TEXT NOT NULL,
                        `localUri` TEXT NOT NULL,
                        `localFilePath` TEXT NOT NULL,
                        `folderName` TEXT NOT NULL,
                        `addedEpochMs` INTEGER NOT NULL,
                        `dateModifiedSec` INTEGER NOT NULL,
                        PRIMARY KEY(`songId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): ZingDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZingDatabase::class.java,
                    "zing_music_offline.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
