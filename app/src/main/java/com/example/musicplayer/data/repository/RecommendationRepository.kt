package com.example.musicplayer.data.repository

import com.example.musicplayer.domain.model.ListeningHistoryItem
import com.example.musicplayer.domain.model.RecommendationBundle
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.usecase.RecommendationEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Local on-device recommendation repository.
 * Combines local Room history, Room favorites, and available catalog tracks strictly on-device.
 * Never transmits listening history or taste profiles over the network.
 */
class RecommendationRepository(
    private val historyRepository: HistoryRepository,
    private val favoritesRepository: FavoritesRepository
) {
    fun computeRecommendations(
        catalogTracks: List<Track>,
        history: List<ListeningHistoryItem>,
        favoriteTrackIds: Set<String>,
        favoriteArtistIds: Set<String> = emptySet(),
        currentTrack: Track? = null,
        isOnline: Boolean = true,
        nowMs: Long = System.currentTimeMillis()
    ): RecommendationBundle {
        return RecommendationEngine.generate(
            catalogTracks = catalogTracks,
            history = history,
            favoriteTrackIds = favoriteTrackIds,
            favoriteArtistIds = favoriteArtistIds,
            currentTrack = currentTrack,
            isOnline = isOnline,
            nowMs = nowMs
        )
    }

    fun observeRecommendations(
        catalogFlow: Flow<List<Track>>,
        isOnlineFlow: Flow<Boolean>,
        currentTrackFlow: Flow<Track?>,
        favoriteArtistIdsFlow: Flow<Set<String>>
    ): Flow<RecommendationBundle> {
        val signalsFlow = combine(
            historyRepository.observeHistory(limit = 500),
            favoritesRepository.favoriteTrackIds,
            favoriteArtistIdsFlow
        ) { history, favIds, favArtistIds ->
            Triple(history, favIds, favArtistIds)
        }
        return combine(
            catalogFlow,
            signalsFlow,
            isOnlineFlow,
            currentTrackFlow
        ) { catalog, (history, favIds, favArtistIds), isOnline, currentTrack ->
            RecommendationEngine.generate(
                catalogTracks = catalog,
                history = history,
                favoriteTrackIds = favIds,
                favoriteArtistIds = favArtistIds,
                currentTrack = currentTrack,
                isOnline = isOnline
            )
        }
    }
}
