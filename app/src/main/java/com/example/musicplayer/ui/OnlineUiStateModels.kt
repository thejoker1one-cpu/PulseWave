package com.example.musicplayer.ui

import com.example.musicplayer.domain.model.Album
import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.SpotifyPodcastShow
import com.example.musicplayer.domain.model.SpotifyRemotePlaylist
import com.example.musicplayer.domain.model.Track

sealed interface CatalogLoadState {
    data object Idle : CatalogLoadState
    data object Loading : CatalogLoadState
    data class Loaded(val warningMessage: String? = null) : CatalogLoadState
    data object Offline : CatalogLoadState
    data class Error(val message: String) : CatalogLoadState
}

data class ArtistProfileUiState(
    val artistId: String = "",
    val artist: Artist? = null,
    val tracks: List<Track> = emptyList(),
    val albums: List<Album> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

data class OnlineSearchUiState(
    val isSearching: Boolean = false,
    val isOfflineSearch: Boolean = false,
    val errorMessage: String? = null,
    val remoteTracks: List<Track> = emptyList(),
    val remoteArtists: List<Artist> = emptyList(),
    val remoteAlbums: List<Album> = emptyList(),
    val remotePlaylists: List<SpotifyRemotePlaylist> = emptyList(),
    val remotePodcasts: List<SpotifyPodcastShow> = emptyList()
)
