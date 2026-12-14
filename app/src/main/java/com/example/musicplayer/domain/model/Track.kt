package com.example.musicplayer.domain.model

/**
 * Unified audio track model supporting legal online streaming providers (Audius, Internet Archive,
 * Jamendo), in-app internal-storage downloads, and legacy local tracks during safe migration.
 */
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val artistId: String,
    val album: String,
    val albumId: String,
    val durationMs: Long,
    val contentUri: String = "",
    val filePath: String? = null,
    val albumArtUri: String? = null,
    val genre: String = "Unknown",
    val mood: MusicMood = MusicMood.CHILL,
    val tempoBpm: Float = 110f,
    val energy: Float = 0.5f,
    val fileSizeBytes: Long = 0L,
    val dateAddedSec: Long = 0L,
    val lrcPath: String? = null,
    val sampleLyricsLrc: String? = null,
    val isDemo: Boolean = false,
    val accentColorHex: Long = 0xFF1ED760,
    val secondaryColorHex: Long = 0xFF121212,
    val regionTag: RegionTag = RegionTag.WORLD,
    // Online streaming & legal download fields (Migration Phase 1)
    val streamUrl: String = "",
    val downloadUrl: String? = null,
    val isStreamable: Boolean = true,
    val isDownloadable: Boolean = false,
    val localFilePath: String? = null,
    val artworkUrl: String? = null,
    val sourceProvider: MusicSourceProvider = MusicSourceProvider.LOCAL_LEGACY,
    val licenseName: String = "",
    val licenseUrl: String? = null
) {
    val isOnlineStreamable: Boolean
        get() = isStreamable && streamUrl.isNotBlank()

    val isDownloadedLocally: Boolean
        get() = !localFilePath.isNullOrBlank()

    val hasPlayableMedia: Boolean
        get() = isDownloadedLocally || isOnlineStreamable || (!isDemo && contentUri.isNotBlank())
}

enum class RegionTag {
    LOCAL,
    KAZAKHSTAN,
    WORLD
}

enum class MusicMood(val id: String, val labelRu: String, val labelKk: String, val labelEn: String) {
    CHILL("chill", "Спокойная", "Тыныш", "Chill"),
    WORKOUT("workout", "Тренировка", "Жаттығу", "Workout"),
    FOCUS("focus", "Концентрация", "Зейін", "Focus"),
    SAD("sad", "Грустная", "Мұңды", "Sad"),
    HAPPY("happy", "Радостная", "Көңілді", "Happy"),
    ENERGETIC("energetic", "Энергичная", "Қуатты", "Energetic")
}
