package com.example.musicplayer.playback

import com.example.musicplayer.domain.model.AppSettings
import com.example.musicplayer.domain.model.RepeatMode
import com.example.musicplayer.domain.model.Track

data class RestoredSession(
    val track: Track,
    val queue: List<Track>,
    val startIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: RepeatMode,
    val volume: Float,
    val shouldAutoStart: Boolean
)

/**
 * Pure restoration resolver matching saved DataStore preferences against available playable tracks
 * (downloaded internal files, cached online tracks, or legacy local tracks).
 * Never restores demo tracks as playable audio and never forces unexpected autoplay on cold launch.
 */
object PlaybackSessionRestorer {

    fun resolve(
        settings: AppSettings,
        availableTracks: List<Track>
    ): RestoredSession? {
        if (availableTracks.isEmpty()) return null
        val savedTrackId = settings.lastTrackId ?: return null
        val playableTracks = availableTracks.filter { !it.isDemo && it.hasPlayableMedia }
        if (playableTracks.isEmpty()) return null

        val index = playableTracks.indexOfFirst { it.id == savedTrackId }
        if (index < 0) return null

        val track = playableTracks[index]
        val clampedPosition = settings.lastPositionMs.coerceIn(0L, track.durationMs.coerceAtLeast(0L))

        return RestoredSession(
            track = track,
            queue = playableTracks,
            startIndex = index,
            positionMs = clampedPosition,
            shuffleEnabled = settings.shuffleEnabled,
            repeatMode = settings.repeatMode,
            volume = settings.playerVolume.coerceIn(0f, 1f),
            shouldAutoStart = false
        )
    }
}
