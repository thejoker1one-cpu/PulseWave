package com.example.musicplayer.ai

import com.example.musicplayer.domain.model.AutoPlaylistType
import com.example.musicplayer.domain.model.ListeningHistoryItem
import com.example.musicplayer.domain.model.MusicMood
import com.example.musicplayer.domain.model.Playlist
import com.example.musicplayer.domain.model.Track

/**
 * On-device scoring contract for coursework intelligent ranking.
 * Full multi-factor ranking, auto-playlists, and smart next-track selection
 * will be expanded in Stage 5 without requiring any external paid API.
 */
data class RankedTrack(
    val track: Track,
    val score: Double,
    val reason: String
)

interface MusicRanking {
    fun rankTracks(
        candidates: List<Track>,
        history: List<ListeningHistoryItem>,
        favoriteIds: Set<String>,
        currentTrack: Track? = null
    ): List<RankedTrack>
}

interface RecommendationEngine {
    fun getRecommendedTracks(
        candidates: List<Track>,
        history: List<ListeningHistoryItem>,
        favoriteIds: Set<String>,
        currentTrack: Track? = null,
        limit: Int = 20
    ): List<RankedTrack>

    fun pickSmartNextTrack(
        currentTrack: Track?,
        candidates: List<Track>,
        history: List<ListeningHistoryItem>,
        favoriteIds: Set<String>,
        recentQueueIds: Set<String> = emptySet()
    ): Track?

    fun recommendByMood(candidates: List<Track>, mood: MusicMood, limit: Int = 20): List<Track>
}

interface PlaylistGenerator {
    fun generateAutoPlaylists(
        allTracks: List<Track>,
        history: List<ListeningHistoryItem>,
        favoriteIds: Set<String>
    ): List<Playlist>

    fun generatePlaylistForType(
        type: AutoPlaylistType,
        allTracks: List<Track>,
        history: List<ListeningHistoryItem>,
        favoriteIds: Set<String>
    ): Playlist
}
