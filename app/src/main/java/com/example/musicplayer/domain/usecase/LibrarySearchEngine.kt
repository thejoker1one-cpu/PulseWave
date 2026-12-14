package com.example.musicplayer.domain.usecase

import com.example.musicplayer.domain.model.Album
import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.Playlist
import com.example.musicplayer.domain.model.SpotifyPodcastShow
import com.example.musicplayer.domain.model.SpotifyRemotePlaylist
import com.example.musicplayer.domain.model.Track

enum class SearchFilter {
    ALL,
    SONGS,
    ARTISTS,
    ALBUMS,
    PLAYLISTS,
    PODCASTS
}

enum class LibraryCategory {
    ALL_SONGS,
    DOWNLOADS,
    PLAYLISTS,
    FAVORITES,
    ARTISTS,
    ALBUMS
}

enum class TrackSortOption {
    TITLE_ASC,
    ARTIST_ASC,
    DURATION_DESC,
    DATE_ADDED_DESC
}

enum class SourceFilter {
    ALL,
    OFFLINE_ONLY,
    ONLINE_ONLY
}

data class SearchResults(
    val tracks: List<Track> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val remotePlaylists: List<SpotifyRemotePlaylist> = emptyList(),
    val podcasts: List<SpotifyPodcastShow> = emptyList()
) {
    val isEmpty: Boolean
        get() = tracks.isEmpty() &&
            artists.isEmpty() &&
            albums.isEmpty() &&
            playlists.isEmpty() &&
            remotePlaylists.isEmpty() &&
            podcasts.isEmpty()
}

/**
 * Pure domain search, filtering, and sorting engine for online & downloaded library views.
 */
object LibrarySearchEngine {

    fun search(
        query: String,
        filter: SearchFilter,
        tracks: List<Track>,
        artists: List<Artist>,
        albums: List<Album>,
        playlists: List<Playlist>
    ): SearchResults {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return SearchResults()

        val matchedTracks = if (filter == SearchFilter.ALL || filter == SearchFilter.SONGS) {
            tracks.filter { track ->
                track.title.lowercase().contains(q) ||
                    track.artist.lowercase().contains(q) ||
                    track.album.lowercase().contains(q) ||
                    track.genre.lowercase().contains(q) ||
                    track.sourceProvider.displayName.lowercase().contains(q) ||
                    track.mood.id.lowercase().contains(q) ||
                    track.mood.labelRu.lowercase().contains(q) ||
                    track.mood.labelEn.lowercase().contains(q) ||
                    track.mood.labelKk.lowercase().contains(q)
            }
        } else {
            emptyList()
        }

        val matchedArtists = if (filter == SearchFilter.ALL || filter == SearchFilter.ARTISTS) {
            artists.filter { artist ->
                artist.name.lowercase().contains(q) ||
                    artist.country.lowercase().contains(q) ||
                    artist.genre.lowercase().contains(q)
            }
        } else {
            emptyList()
        }

        val matchedAlbums = if (filter == SearchFilter.ALL || filter == SearchFilter.ALBUMS) {
            albums.filter { album ->
                album.title.lowercase().contains(q) ||
                    album.artistName.lowercase().contains(q)
            }
        } else {
            emptyList()
        }

        val matchedPlaylists = if (filter == SearchFilter.ALL || filter == SearchFilter.PLAYLISTS) {
            playlists.filter { playlist ->
                playlist.name.lowercase().contains(q) ||
                    playlist.description.lowercase().contains(q)
            }
        } else {
            emptyList()
        }

        return SearchResults(
            tracks = matchedTracks,
            artists = matchedArtists,
            albums = matchedAlbums,
            playlists = matchedPlaylists
        )
    }

    fun filterAndSortTracks(
        tracks: List<Track>,
        sourceFilter: SourceFilter,
        sortOption: TrackSortOption,
        inlineQuery: String = ""
    ): List<Track> {
        val q = inlineQuery.trim().lowercase()
        val filtered = tracks.filter { track ->
            val sourceOk = when (sourceFilter) {
                SourceFilter.ALL -> true
                SourceFilter.OFFLINE_ONLY -> track.isDownloadedLocally
                SourceFilter.ONLINE_ONLY -> track.isOnlineStreamable
            }
            val queryOk = q.isEmpty() ||
                track.title.lowercase().contains(q) ||
                track.artist.lowercase().contains(q) ||
                track.album.lowercase().contains(q) ||
                track.genre.lowercase().contains(q)
            sourceOk && queryOk
        }

        return when (sortOption) {
            TrackSortOption.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
            TrackSortOption.ARTIST_ASC -> filtered.sortedBy { it.artist.lowercase() }
            TrackSortOption.DURATION_DESC -> filtered.sortedByDescending { it.durationMs }
            TrackSortOption.DATE_ADDED_DESC -> filtered.sortedByDescending { it.dateAddedSec }
        }
    }
}
