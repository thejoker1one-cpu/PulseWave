package com.example.musicplayer.domain.model

data class ListeningHistoryItem(
    val id: Long = 0,
    val trackId: String,
    val playedAt: Long,
    val listenDurationMs: Long,
    val lastPositionMs: Long = 0L,
    val wasSkipped: Boolean = false,
    val playCount: Int = 1
)

data class LyricLine(
    val timestampMs: Long,
    val text: String
)

data class TrackLyrics(
    val trackId: String,
    val rawText: String,
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val sourceLabel: String,
    val offsetMs: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)

data class DuplicateGroup(
    val checksum: String,
    val fileSizeBytes: Long,
    val matchReason: String,
    val tracks: List<Track>
)

data class GenreCategory(
    val id: String,
    val name: String,
    val colorHex: Long,
    val secondaryColorHex: Long,
    val isMood: Boolean = false
)

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class PlaybackSourceMode {
    OFFLINE,
    ONLINE,
    UNAVAILABLE
}

data class PlaybackState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val sourceMode: PlaybackSourceMode = PlaybackSourceMode.UNAVAILABLE,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val isSmartNextEnabled: Boolean = true,
    val volume: Float = 1.0f,
    val sleepTimerRemainingMs: Long? = null,
    val sleepTimerState: SleepTimerState = SleepTimerState(),
    val activeDevice: SpotifyDevice? = null,
    val playbackContext: SpotifyPlaybackContext? = null
)

enum class AppLanguage(val tag: String, val displayName: String) {
    RUSSIAN("ru", "Русский"),
    KAZAKH("kk", "Қазақша"),
    ENGLISH("en", "English");

    companion object {
        fun fromTag(tag: String): AppLanguage =
            entries.firstOrNull { it.tag == tag } ?: RUSSIAN
    }
}

enum class AppThemeMode {
    DARK_SPOTIFY,
    AMOLED_BLACK,
    DARK_FOREST
}

enum class CoverQuality {
    STANDARD,
    HIGH
}

data class AppSettings(
    val language: AppLanguage = AppLanguage.RUSSIAN,
    val themeMode: AppThemeMode = AppThemeMode.DARK_SPOTIFY,
    val coverQuality: CoverQuality = CoverQuality.HIGH,
    val autoPlayEnabled: Boolean = true,
    val smartNextEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val gaplessPlayback: Boolean = true,
    val useDemoCatalogFallback: Boolean = true,
    val lastTrackId: String? = null,
    val lastPositionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playerVolume: Float = 1.0f,
    val autoConnectSpotify: Boolean = true,
    val geminiApiKey: String = "",
    val minecraftAmbientMusicEnabled: Boolean = true
)
