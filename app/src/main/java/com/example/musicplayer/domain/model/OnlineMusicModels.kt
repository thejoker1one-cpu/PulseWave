package com.example.musicplayer.domain.model

enum class MusicSourceProvider(val id: String, val displayName: String) {
    SPOTIFY("spotify", "Spotify"),
    DEEZER("deezer", "World Charts"),
    SOUNDCLOUD("soundcloud", "SoundCloud"),
    AUDIUS("audius", "Audius"),
    INTERNET_ARCHIVE("internet_archive", "Internet Archive"),
    JAMENDO("jamendo", "Jamendo"),
    LOCAL_LEGACY("local_legacy", "Local");

    companion object {
        fun fromId(id: String?): MusicSourceProvider =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: LOCAL_LEGACY
    }
}

enum class DownloadStatus {
    NOT_DOWNLOADED,
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class TrackDownloadState(
    val trackId: String,
    val status: DownloadStatus = DownloadStatus.NOT_DOWNLOADED,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val localFilePath: String? = null,
    val checksumSha256: String? = null,
    val errorMessage: String? = null
)
