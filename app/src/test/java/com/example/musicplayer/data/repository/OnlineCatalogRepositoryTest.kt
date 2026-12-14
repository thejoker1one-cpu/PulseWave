package com.example.musicplayer.data.repository

import com.example.musicplayer.data.local.dao.CachedTrackDao
import com.example.musicplayer.data.local.entities.CachedTrackEntity
import com.example.musicplayer.data.remote.NetworkConnectivity
import com.example.musicplayer.data.remote.OnlineCatalogPage
import com.example.musicplayer.data.remote.OnlineMusicProvider
import com.example.musicplayer.data.remote.OnlineResult
import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineCatalogRepositoryTest {

    private class FakeCachedTrackDao : CachedTrackDao {
        private val map = linkedMapOf<String, CachedTrackEntity>()
        private val flow = MutableStateFlow<List<CachedTrackEntity>>(emptyList())
        override fun observeCachedTracks(): Flow<List<CachedTrackEntity>> = flow
        override suspend fun getById(trackId: String): CachedTrackEntity? = map[trackId]
        override suspend fun upsertAll(tracks: List<CachedTrackEntity>) {
            tracks.forEach { map[it.id] = it }
            flow.value = map.values.toList()
        }
        override suspend fun upsert(track: CachedTrackEntity) {
            map[track.id] = track
            flow.value = map.values.toList()
        }
        override suspend fun pruneOldCache(olderThanMs: Long) {}
    }

    private class FakeNetwork(initialOnline: Boolean) : NetworkConnectivity {
        private val state = MutableStateFlow(initialOnline)
        override val isOnline: StateFlow<Boolean> = state
        override fun isOnlineNow(): Boolean = state.value
    }

    private fun stubProvider(
        type: MusicSourceProvider,
        configured: Boolean = true,
        result: OnlineResult<OnlineCatalogPage>
    ) = object : OnlineMusicProvider {
        override val providerType: MusicSourceProvider = type
        override val displayName: String = type.displayName
        override val isConfigured: Boolean = configured
        override suspend fun getTrending(limit: Int) = result
        override suspend fun search(query: String, limit: Int) = result
        override suspend fun getByGenre(genre: String, limit: Int) = result
        override suspend fun getArtistProfile(artistId: String): OnlineResult<Pair<Artist, List<Track>>> =
            OnlineResult.Error(displayName, "stub")
    }

    @Test
    fun fetchTrending_returnsNetworkUnavailableWhenOffline() = runBlocking {
        val repo = OnlineCatalogRepository(
            providers = emptyList(),
            cachedTrackDao = FakeCachedTrackDao(),
            networkConnectivity = FakeNetwork(initialOnline = false)
        )

        assertTrue(repo.fetchTrending() is OnlineResult.NetworkUnavailable)
    }

    @Test
    fun fetchTrending_aggregatesHealthyProviderCachesInRoomAndWarnsOnPartialFailure() = runBlocking {
        val cacheDao = FakeCachedTrackDao()
        val track = Track(
            id = "audius_1",
            title = "Real Stream Track",
            artist = "Indie Artist",
            artistId = "audius_user_1",
            album = "Electronic",
            albumId = "audius_alb_1",
            durationMs = 200_000L,
            streamUrl = "https://discoveryprovider.audius.co/v1/tracks/1/stream?app_name=PulseWave",
            downloadUrl = "https://discoveryprovider.audius.co/v1/tracks/1/download?app_name=PulseWave",
            isStreamable = true,
            isDownloadable = true,
            sourceProvider = MusicSourceProvider.AUDIUS,
            licenseName = "Audius Open Stream & Download"
        )

        val audius = stubProvider(
            type = MusicSourceProvider.AUDIUS,
            result = OnlineResult.Success(OnlineCatalogPage(tracks = listOf(track)), "Audius")
        )
        val archiveDown = stubProvider(
            type = MusicSourceProvider.INTERNET_ARCHIVE,
            result = OnlineResult.Error("Internet Archive", "Timeout")
        )
        val jamendoInactive = stubProvider(
            type = MusicSourceProvider.JAMENDO,
            configured = false,
            result = OnlineResult.Error("Jamendo", "Not configured")
        )

        val repo = OnlineCatalogRepository(
            providers = listOf(audius, archiveDown, jamendoInactive),
            cachedTrackDao = cacheDao,
            networkConnectivity = FakeNetwork(initialOnline = true)
        )

        val result = repo.fetchTrending()
        assertTrue(result is OnlineResult.Success)
        val success = result as OnlineResult.Success
        assertEquals(1, success.data.tracks.size)
        assertNotNull(success.warningMessage)

        // Verify metadata was cached in Room for offline access
        val cached = repo.cachedTracks.first()
        assertEquals(1, cached.size)
        assertEquals("audius_1", cached.first().id)
    }
}
