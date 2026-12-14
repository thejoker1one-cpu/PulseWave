package com.example.musicplayer.data.remote

import com.example.musicplayer.data.local.dao.CachedTrackDao
import com.example.musicplayer.data.local.entities.CachedTrackEntity
import com.example.musicplayer.data.repository.OnlineCatalogRepository
import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderFallbackTest {

    private class FakeCacheDao : CachedTrackDao {
        private val flow = MutableStateFlow<List<CachedTrackEntity>>(emptyList())
        override fun observeCachedTracks(): Flow<List<CachedTrackEntity>> = flow
        override suspend fun getById(trackId: String): CachedTrackEntity? = null
        override suspend fun upsertAll(tracks: List<CachedTrackEntity>) {}
        override suspend fun upsert(track: CachedTrackEntity) {}
        override suspend fun pruneOldCache(olderThanMs: Long) {}
    }

    private val alwaysOnline = object : NetworkConnectivity {
        override val isOnline: StateFlow<Boolean> = MutableStateFlow(true)
        override fun isOnlineNow(): Boolean = true
    }

    private fun provider(
        type: MusicSourceProvider,
        configured: Boolean = true,
        result: OnlineResult<OnlineCatalogPage>
    ) = object : OnlineMusicProvider {
        override val providerType = type
        override val displayName = type.displayName
        override val isConfigured = configured
        override suspend fun getTrending(limit: Int) = result
        override suspend fun search(query: String, limit: Int) = result
        override suspend fun getByGenre(genre: String, limit: Int) = result
        override suspend fun getArtistProfile(artistId: String): OnlineResult<Pair<Artist, List<Track>>> =
            OnlineResult.Error(displayName, "n/a")
    }

    @Test
    fun whenPrimaryAudiusFails_internetArchiveStillSucceedsWithWarning() = runBlocking {
        val archiveTrack = Track(
            id = "archive_ok",
            title = "Open Symphony",
            artist = "CC Orchestra",
            artistId = "arc_1",
            album = "Public Domain",
            albumId = "alb_1",
            durationMs = 240_000L,
            streamUrl = "https://archive.org/download/ok/track.mp3",
            downloadUrl = "https://archive.org/download/ok/track.mp3",
            isStreamable = true,
            isDownloadable = true,
            sourceProvider = MusicSourceProvider.INTERNET_ARCHIVE
        )

        val repo = OnlineCatalogRepository(
            providers = listOf(
                provider(MusicSourceProvider.AUDIUS, result = OnlineResult.Error("Audius", "HTTP 503")),
                provider(
                    MusicSourceProvider.INTERNET_ARCHIVE,
                    result = OnlineResult.Success(OnlineCatalogPage(tracks = listOf(archiveTrack)), "Internet Archive")
                ),
                provider(MusicSourceProvider.JAMENDO, configured = false, result = OnlineResult.Error("Jamendo", "Off"))
            ),
            cachedTrackDao = FakeCacheDao(),
            networkConnectivity = alwaysOnline
        )

        val res = repo.fetchTrending()
        assertTrue(res is OnlineResult.Success)
        val ok = res as OnlineResult.Success
        assertEquals(1, ok.data.tracks.size)
        assertEquals("archive_ok", ok.data.tracks.first().id)
        assertNotNull(ok.warningMessage)
    }

    @Test
    fun whenAllConfiguredProvidersFail_returnsClearUserError() = runBlocking {
        val repo = OnlineCatalogRepository(
            providers = listOf(
                provider(MusicSourceProvider.AUDIUS, result = OnlineResult.Error("Audius", "Down")),
                provider(MusicSourceProvider.INTERNET_ARCHIVE, result = OnlineResult.Error("Internet Archive", "Down"))
            ),
            cachedTrackDao = FakeCacheDao(),
            networkConnectivity = alwaysOnline
        )

        val res = repo.fetchTrending()
        assertTrue(res is OnlineResult.Error)
        assertTrue((res as OnlineResult.Error).userMessage.isNotBlank())
    }
}
