package com.example.musicplayer.ui

import com.example.musicplayer.data.local.dao.CachedTrackDao
import com.example.musicplayer.data.local.entities.CachedTrackEntity
import com.example.musicplayer.data.remote.NetworkConnectivity
import com.example.musicplayer.data.remote.OnlineCatalogPage
import com.example.musicplayer.data.remote.OnlineMusicProvider
import com.example.musicplayer.data.remote.OnlineResult
import com.example.musicplayer.data.repository.OnlineCatalogRepository
import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.usecase.LibrarySearchEngine
import com.example.musicplayer.domain.usecase.SearchFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineSearchViewModelTest {

    private class FakeCache : CachedTrackDao {
        private val flow = MutableStateFlow<List<CachedTrackEntity>>(emptyList())
        override fun observeCachedTracks(): Flow<List<CachedTrackEntity>> = flow
        override suspend fun getById(trackId: String): CachedTrackEntity? = null
        override suspend fun upsertAll(tracks: List<CachedTrackEntity>) {}
        override suspend fun upsert(track: CachedTrackEntity) {}
        override suspend fun pruneOldCache(olderThanMs: Long) {}
    }

    @Test
    fun searchOnline_returnsMatchesWhenOnlineAndBlocksNetworkWhenOffline() = runBlocking {
        val onlineState = MutableStateFlow(true)
        val network = object : NetworkConnectivity {
            override val isOnline: StateFlow<Boolean> = onlineState
            override fun isOnlineNow(): Boolean = onlineState.value
        }

        val track = Track(
            id = "audius_search_1",
            title = "Midnight Lo-Fi",
            artist = "BeatMaker",
            artistId = "audius_user_9",
            album = "Lo-Fi",
            albumId = "alb_9",
            durationMs = 190_000L,
            genre = "Lo-Fi",
            streamUrl = "https://discoveryprovider.audius.co/v1/tracks/9/stream?app_name=PulseWave",
            isStreamable = true,
            sourceProvider = MusicSourceProvider.AUDIUS
        )

        val provider = object : OnlineMusicProvider {
            override val providerType = MusicSourceProvider.AUDIUS
            override val displayName = "Audius"
            override val isConfigured = true
            override suspend fun getTrending(limit: Int) = OnlineResult.Success(OnlineCatalogPage(), displayName)
            override suspend fun search(query: String, limit: Int): OnlineResult<OnlineCatalogPage> {
                val matched = if (query.contains("Lo-Fi", ignoreCase = true)) listOf(track) else emptyList()
                return OnlineResult.Success(OnlineCatalogPage(tracks = matched), displayName)
            }
            override suspend fun getByGenre(genre: String, limit: Int) = OnlineResult.Success(OnlineCatalogPage(), displayName)
            override suspend fun getArtistProfile(artistId: String): OnlineResult<Pair<Artist, List<Track>>> =
                OnlineResult.Error(displayName, "none")
        }

        val repo = OnlineCatalogRepository(listOf(provider), FakeCache(), network)

        // Online search succeeds
        val onlineRes = repo.searchOnline("Lo-Fi")
        assertTrue(onlineRes is OnlineResult.Success)
        assertEquals(1, (onlineRes as OnlineResult.Success).data.tracks.size)

        // Offline search does not return network results
        onlineState.value = false
        val offlineRes = repo.searchOnline("Lo-Fi")
        assertTrue(offlineRes is OnlineResult.NetworkUnavailable)

        // Offline search strictly searches downloaded tracks only
        val downloadedOnly = listOf(track.copy(localFilePath = "/files/downloads/audius_search_1.mp3"))
        val localHit = LibrarySearchEngine.search("Lo-Fi", SearchFilter.ALL, downloadedOnly, emptyList(), emptyList(), emptyList())
        assertEquals(1, localHit.tracks.size)
        val localMiss = LibrarySearchEngine.search("Unreachable", SearchFilter.ALL, downloadedOnly, emptyList(), emptyList(), emptyList())
        assertTrue(localMiss.isEmpty)
    }
}
