package com.example.musicplayer.data.remote

import com.example.musicplayer.domain.model.Album
import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Playlist
import com.example.musicplayer.domain.model.SpotifyPodcastShow
import com.example.musicplayer.domain.model.SpotifyRemotePlaylist
import com.example.musicplayer.domain.model.Track

data class OnlineCatalogPage(
    val tracks: List<Track> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val remotePlaylists: List<SpotifyRemotePlaylist> = emptyList(),
    val podcasts: List<SpotifyPodcastShow> = emptyList()
)

sealed interface OnlineResult<out T> {
    data class Success<T>(
        val data: T,
        val providerName: String,
        val warningMessage: String? = null
    ) : OnlineResult<T>

    data object NetworkUnavailable : OnlineResult<Nothing>

    data class Error(
        val providerName: String,
        val userMessage: String
    ) : OnlineResult<Nothing>
}

/**
 * Unified provider interface so new legal streaming APIs can be added without modifying
 * playback, downloads, ViewModels, or UI screens.
 */
interface OnlineMusicProvider {
    val providerType: MusicSourceProvider
    val displayName: String
    val isConfigured: Boolean

    suspend fun getTrending(limit: Int = 25): OnlineResult<OnlineCatalogPage>

    suspend fun search(query: String, limit: Int = 25): OnlineResult<OnlineCatalogPage>

    suspend fun getByGenre(genre: String, limit: Int = 25): OnlineResult<OnlineCatalogPage>

    suspend fun getArtistProfile(artistId: String): OnlineResult<Pair<Artist, List<Track>>>
}
