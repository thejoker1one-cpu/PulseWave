package com.example.musicplayer.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.musicplayer.data.local.dao.CachedTrackDao
import com.example.musicplayer.data.local.dao.DownloadedTrackDao
import com.example.musicplayer.data.local.dao.FavoriteDao
import com.example.musicplayer.data.local.dao.HistoryDao
import com.example.musicplayer.data.local.dao.LyricsDao
import com.example.musicplayer.data.local.dao.PlaylistDao
import com.example.musicplayer.data.local.dao.SearchHistoryDao
import com.example.musicplayer.data.local.dao.TrackFeatureDao
import com.example.musicplayer.data.local.entities.CachedTrackEntity
import com.example.musicplayer.data.local.entities.DownloadedTrackEntity
import com.example.musicplayer.data.local.entities.FavoriteEntity
import com.example.musicplayer.data.local.entities.ListeningHistoryEntity
import com.example.musicplayer.data.local.entities.LyricsEntity
import com.example.musicplayer.data.local.entities.PlaylistEntity
import com.example.musicplayer.data.local.entities.PlaylistTrackEntity
import com.example.musicplayer.data.local.entities.SearchQueryEntity
import com.example.musicplayer.data.local.entities.TrackFeatureEntity

@Database(
    entities = [
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        FavoriteEntity::class,
        ListeningHistoryEntity::class,
        TrackFeatureEntity::class,
        SearchQueryEntity::class,
        CachedTrackEntity::class,
        DownloadedTrackEntity::class,
        LyricsEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun playlistDao(): PlaylistDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun historyDao(): HistoryDao
    abstract fun trackFeatureDao(): TrackFeatureDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun cachedTrackDao(): CachedTrackDao
    abstract fun downloadedTrackDao(): DownloadedTrackDao
    abstract fun lyricsDao(): LyricsDao

    companion object {
        private const val DB_NAME = "intelligent_music_player.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `local_tracks` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `artistId` TEXT NOT NULL,
                        `album` TEXT NOT NULL,
                        `albumId` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `contentUri` TEXT NOT NULL,
                        `filePath` TEXT,
                        `albumArtUri` TEXT,
                        `genre` TEXT NOT NULL,
                        `moodId` TEXT NOT NULL,
                        `tempoBpm` REAL NOT NULL,
                        `energy` REAL NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `dateAddedSec` INTEGER NOT NULL,
                        `lrcPath` TEXT,
                        `accentColorHex` INTEGER NOT NULL,
                        `secondaryColorHex` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_tracks` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `artistId` TEXT NOT NULL,
                        `album` TEXT NOT NULL,
                        `albumId` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `streamUrl` TEXT NOT NULL,
                        `downloadUrl` TEXT,
                        `isStreamable` INTEGER NOT NULL,
                        `isDownloadable` INTEGER NOT NULL,
                        `artworkUrl` TEXT,
                        `genre` TEXT NOT NULL,
                        `moodId` TEXT NOT NULL,
                        `tempoBpm` REAL NOT NULL,
                        `energy` REAL NOT NULL,
                        `sourceProvider` TEXT NOT NULL,
                        `licenseName` TEXT NOT NULL,
                        `licenseUrl` TEXT,
                        `accentColorHex` INTEGER NOT NULL,
                        `secondaryColorHex` INTEGER NOT NULL,
                        `cachedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_tracks_sourceProvider` ON `cached_tracks` (`sourceProvider`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_tracks_cachedAt` ON `cached_tracks` (`cachedAt`)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `downloaded_tracks` (
                        `trackId` TEXT NOT NULL,
                        `localFilePath` TEXT NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `downloadedAt` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `checksumSha256` TEXT,
                        `errorMessage` TEXT,
                        `sourceProvider` TEXT NOT NULL,
                        `licenseName` TEXT NOT NULL,
                        PRIMARY KEY(`trackId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_downloaded_tracks_status` ON `downloaded_tracks` (`status`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_downloaded_tracks_checksumSha256` ON `downloaded_tracks` (`checksumSha256`)"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `local_tracks`")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lyrics_cache` (
                        `trackId` TEXT NOT NULL,
                        `rawLrc` TEXT NOT NULL,
                        `isSynced` INTEGER NOT NULL,
                        `sourceLabel` TEXT NOT NULL,
                        `offsetMs` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`trackId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "ALTER TABLE `listening_history` ADD COLUMN `lastPositionMs` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        @Volatile
        private var instance: MusicDatabase? = null

        fun getInstance(context: Context): MusicDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MusicDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
