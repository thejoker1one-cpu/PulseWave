package com.example.musicplayer.data.repository

import com.example.musicplayer.data.local.dao.FavoriteDao
import com.example.musicplayer.data.local.entities.FavoriteEntity
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class FavoritesSortOption {
    DATE_ADDED_DESC,
    TITLE_ASC
}

/**
 * Dedicated repository for Favorites persisted in Room (`favorites` table).
 * Enforces unique track IDs and excludes DEMO tracks.
 */
class FavoritesRepository(
    private val favoriteDao: FavoriteDao
) {
    val favoriteTrackIds: Flow<Set<String>> = favoriteDao.observeFavoriteIds().map { it.toSet() }

    val favoriteAddedAtMap: Flow<Map<String, Long>> = favoriteDao.observeFavorites().map { list ->
        list.associate { it.trackId to it.addedAt }
    }

    suspend fun toggleFavorite(track: Track): Boolean {
        if (track.isDemo) return false
        return toggleFavoriteById(track.id)
    }

    suspend fun toggleFavoriteById(trackId: String): Boolean {
        if (trackId.startsWith("demo_")) return false
        return if (favoriteDao.isFavorite(trackId)) {
            favoriteDao.removeFavorite(trackId)
            false
        } else {
            favoriteDao.addFavorite(FavoriteEntity(trackId = trackId, addedAt = System.currentTimeMillis()))
            true
        }
    }

    companion object {
        fun sortFavorites(
            tracks: List<Track>,
            addedAtMap: Map<String, Long>,
            sortOption: FavoritesSortOption
        ): List<Track> {
            return when (sortOption) {
                FavoritesSortOption.DATE_ADDED_DESC ->
                    tracks.sortedByDescending { addedAtMap[it.id] ?: 0L }
                FavoritesSortOption.TITLE_ASC ->
                    tracks.sortedBy { it.title.lowercase() }
            }
        }
    }
}
