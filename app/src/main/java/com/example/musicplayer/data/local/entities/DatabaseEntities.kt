package com.example.musicplayer.data.local.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val coverColorHex: Long = 0xFF1ED760,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["playlistId"]), Index(value = ["trackId"])]
)
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackId: String,
    val position: Int,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val trackId: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "listening_history",
    indices = [Index(value = ["trackId"]), Index(value = ["playedAt"])]
)
data class ListeningHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackId: String,
    val playedAt: Long = System.currentTimeMillis(),
    val listenDurationMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val wasSkipped: Boolean = false
)

@Entity(tableName = "track_features")
data class TrackFeatureEntity(
    @PrimaryKey val trackId: String,
    val genre: String,
    val moodId: String,
    val tempoBpm: Float,
    val energy: Float,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val checksumSha256: String? = null
)

@Entity(tableName = "search_history")
data class SearchQueryEntity(
    @PrimaryKey val query: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cached_tracks",
    indices = [Index(value = ["sourceProvider"]), Index(value = ["cachedAt"])]
)
data class CachedTrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val artistId: String,
    val album: String,
    val albumId: String,
    val durationMs: Long,
    val streamUrl: String,
    val downloadUrl: String?,
    val isStreamable: Boolean,
    val isDownloadable: Boolean,
    val artworkUrl: String?,
    val genre: String,
    val moodId: String,
    val tempoBpm: Float,
    val energy: Float,
    val sourceProvider: String,
    val licenseName: String,
    val licenseUrl: String?,
    val accentColorHex: Long,
    val secondaryColorHex: Long,
    val cachedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "downloaded_tracks",
    indices = [Index(value = ["status"]), Index(value = ["checksumSha256"])]
)
data class DownloadedTrackEntity(
    @PrimaryKey val trackId: String,
    val localFilePath: String,
    val fileSizeBytes: Long,
    val downloadedAt: Long = System.currentTimeMillis(),
    val status: String,
    val checksumSha256: String? = null,
    val errorMessage: String? = null,
    val sourceProvider: String = "",
    val licenseName: String = ""
)

@Entity(tableName = "lyrics_cache")
data class LyricsEntity(
    @PrimaryKey val trackId: String,
    val rawLrc: String,
    val isSynced: Boolean,
    val sourceLabel: String,
    val offsetMs: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)
