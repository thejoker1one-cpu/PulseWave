package com.example.musicplayer.data.repository

import com.example.musicplayer.data.local.dao.CachedTrackDao
import com.example.musicplayer.data.local.entities.CachedTrackEntity
import com.example.musicplayer.data.remote.NetworkConnectivity
import com.example.musicplayer.data.remote.OnlineCatalogPage
import com.example.musicplayer.data.remote.OnlineMusicProvider
import com.example.musicplayer.data.remote.OnlineResult
import com.example.musicplayer.domain.model.Album
import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.MusicMood
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.RegionTag
import com.example.musicplayer.domain.model.SpotifyPodcastShow
import com.example.musicplayer.domain.model.SpotifyRemotePlaylist
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Aggregates all configured [OnlineMusicProvider] implementations (Audius, Internet Archive,
 * optional Jamendo), handles partial outages & offline mode cleanly, and caches fetched track
 * metadata in Room (`cached_tracks`) so playlists, favorites, and offline views stay populated.
 */
class OnlineCatalogRepository(
    private val providers: List<OnlineMusicProvider>,
    private val cachedTrackDao: CachedTrackDao,
    private val networkConnectivity: NetworkConnectivity
) {
    val cachedTracks: Flow<List<Track>> = cachedTrackDao.observeCachedTracks().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun cacheTracks(tracks: List<Track>) {
        val valid = tracks.filter { !it.isDemo && it.id.isNotBlank() }.distinctBy { it.id }
        if (valid.isNotEmpty()) {
            cachedTrackDao.upsertAll(valid.map { it.toCachedEntity() })
        }
    }

    suspend fun fetchTrending(limitPerProvider: Int = 20): OnlineResult<OnlineCatalogPage> {
        if (!networkConnectivity.isOnlineNow()) {
            return OnlineResult.NetworkUnavailable
        }
        return aggregateFromProviders { provider -> provider.getTrending(limitPerProvider) }
    }

    suspend fun searchOnline(query: String, limitPerProvider: Int = 20): OnlineResult<OnlineCatalogPage> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return OnlineResult.Success(OnlineCatalogPage(), "PulseWave")
        }
        if (!networkConnectivity.isOnlineNow()) {
            return OnlineResult.NetworkUnavailable
        }
        return aggregateFromProviders { provider -> provider.search(trimmed, limitPerProvider) }
    }

    suspend fun fetchByGenre(genre: String, limitPerProvider: Int = 20): OnlineResult<OnlineCatalogPage> {
        if (!networkConnectivity.isOnlineNow()) {
            return OnlineResult.NetworkUnavailable
        }
        return aggregateFromProviders { provider -> provider.getByGenre(genre, limitPerProvider) }
    }

    suspend fun fetchArtistProfile(
        providerType: MusicSourceProvider,
        artistId: String
    ): OnlineResult<Pair<Artist, List<Track>>> {
        if (!networkConnectivity.isOnlineNow()) {
            return OnlineResult.NetworkUnavailable
        }
        val provider = providers.firstOrNull { it.providerType == providerType && it.isConfigured }
            ?: return OnlineResult.Error(providerType.displayName, "Источник недоступен.")
        val result = provider.getArtistProfile(artistId)
        if (result is OnlineResult.Success && result.data.second.isNotEmpty()) {
            cachedTrackDao.upsertAll(result.data.second.map { it.toCachedEntity() })
        }
        return result
    }

    private suspend fun aggregateFromProviders(
        call: suspend (OnlineMusicProvider) -> OnlineResult<OnlineCatalogPage>
    ): OnlineResult<OnlineCatalogPage> = coroutineScope {
        val activeProviders = providers.filter { it.isConfigured }
        if (activeProviders.isEmpty()) {
            return@coroutineScope OnlineResult.Error(
                providerName = "PulseWave",
                userMessage = "Не настроен ни один онлайн-источник музыки."
            )
        }

        val responses = activeProviders.map { provider ->
            async { provider to call(provider) }
        }.awaitAll()

        val tracks = mutableListOf<Track>()
        val artists = mutableListOf<Artist>()
        val albums = mutableListOf<Album>()
        val remotePlaylists = mutableListOf<SpotifyRemotePlaylist>()
        val podcasts = mutableListOf<SpotifyPodcastShow>()
        val errors = mutableListOf<String>()
        val succeededNames = mutableListOf<String>()

        for ((provider, res) in responses) {
            when (res) {
                is OnlineResult.Success -> {
                    succeededNames.add(provider.displayName)
                    tracks.addAll(res.data.tracks)
                    artists.addAll(res.data.artists)
                    albums.addAll(res.data.albums)
                    remotePlaylists.addAll(res.data.remotePlaylists)
                    podcasts.addAll(res.data.podcasts)
                }

                is OnlineResult.Error -> {
                    errors.add("${provider.displayName}: ${res.userMessage}")
                }

                is OnlineResult.NetworkUnavailable -> {
                    return@coroutineScope OnlineResult.NetworkUnavailable
                }
            }
        }

        val uniqueTracks = tracks
            .filter { it.isOnlineStreamable }
            .distinctBy { it.id }
            .distinctBy { it.streamUrl }
        val uniqueArtists = artists.distinctBy { it.id }
        val uniqueAlbums = albums.distinctBy { it.id }
        val uniqueRemotePlaylists = remotePlaylists.distinctBy { it.id }
        val uniquePodcasts = podcasts.distinctBy { it.id }

        if (uniqueTracks.isNotEmpty()) {
            cachedTrackDao.upsertAll(uniqueTracks.map { it.toCachedEntity() })
        }

        if (succeededNames.isEmpty() && errors.isNotEmpty()) {
            return@coroutineScope OnlineResult.Error(
                providerName = activeProviders.joinToString(", ") { it.displayName },
                userMessage = "Онлайн-источники музыки временно недоступны. Проверьте подключение к интернету или откройте раздел «Скачанные»."
            )
        }

        val partialWarning = if (errors.isNotEmpty() && succeededNames.isNotEmpty()) {
            "Часть источников временно недоступна (${errors.size}). Показаны треки из: ${succeededNames.joinToString(", ")}."
        } else {
            null
        }

        OnlineResult.Success(
            data = OnlineCatalogPage(
                tracks = uniqueTracks,
                artists = uniqueArtists,
                albums = uniqueAlbums,
                remotePlaylists = uniqueRemotePlaylists,
                podcasts = uniquePodcasts
            ),
            providerName = succeededNames.joinToString(", "),
            warningMessage = partialWarning
        )
    }

    private fun Track.toCachedEntity(): CachedTrackEntity = CachedTrackEntity(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        streamUrl = streamUrl,
        downloadUrl = downloadUrl,
        isStreamable = isStreamable,
        isDownloadable = isDownloadable,
        artworkUrl = artworkUrl,
        genre = genre,
        moodId = mood.id,
        tempoBpm = tempoBpm,
        energy = energy,
        sourceProvider = sourceProvider.id,
        licenseName = licenseName,
        licenseUrl = licenseUrl,
        accentColorHex = accentColorHex,
        secondaryColorHex = secondaryColorHex,
        cachedAt = System.currentTimeMillis()
    )

    private fun CachedTrackEntity.toDomain(): Track = Track(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        genre = genre,
        mood = MusicMood.entries.firstOrNull { it.id == moodId } ?: MusicMood.CHILL,
        tempoBpm = tempoBpm,
        energy = energy,
        isDemo = false,
        accentColorHex = accentColorHex,
        secondaryColorHex = secondaryColorHex,
        regionTag = RegionTag.WORLD,
        streamUrl = streamUrl,
        downloadUrl = downloadUrl,
        isStreamable = isStreamable,
        isDownloadable = isDownloadable,
        artworkUrl = artworkUrl,
        sourceProvider = MusicSourceProvider.fromId(sourceProvider),
        licenseName = licenseName,
        licenseUrl = licenseUrl
    )
}
