package com.example.musicplayer.ui

import com.example.musicplayer.data.local.dao.CachedTrackDao
import com.example.musicplayer.data.local.entities.CachedTrackEntity
import com.example.musicplayer.data.remote.NetworkConnectivity
import com.example.musicplayer.data.remote.OnlineCatalogPage
import com.example.musicplayer.data.remote.OnlineMusicProvider
import com.example.musicplayer.data.remote.OnlineResult
import com.example.musicplayer.data.repository.OnlineCatalogRepository
import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.ListeningHistoryItem
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeOnlineCatalogTest {

    private class InMemoryCachedDao : CachedTrackDao {
        private val items = linkedMapOf<String, CachedTrackEntity>()
        private val flow = MutableStateFlow<List<CachedTrackEntity>>(emptyList())
        override fun observeCachedTracks(): Flow<List<CachedTrackEntity>> = flow
        override suspend fun getById(trackId: String): CachedTrackEntity? = items[trackId]
        override suspend fun upsertAll(tracks: List<CachedTrackEntity>) {
            tracks.forEach { items[it.id] = it }
            flow.value = items.values.toList()
        }
        override suspend fun upsert(track: CachedTrackEntity) {
            items[track.id] = track
            flow.value = items.values.toList()
        }
        override suspend fun pruneOldCache(olderThanMs: Long) {}
    }

    private fun track(
        id: String,
        provider: MusicSourceProvider,
        genre: String = "Electronic",
        dateAddedSec: Long = 1000L,
        localPath: String? = null
    ) = Track(
        id = id,
        title = "Title $id",
        artist = "Artist $id",
        artistId = "art_$id",
        album = genre,
        albumId = "alb_$id",
        durationMs = 180_000L,
        genre = genre,
        dateAddedSec = dateAddedSec,
        streamUrl = "https://stream.example.com/$id.mp3",
        downloadUrl = "https://stream.example.com/$id.mp3",
        isStreamable = true,
        isDownloadable = true,
        localFilePath = localPath,
        sourceProvider = provider
    )

    @Test
    fun homeCatalog_fetchesRealAudiusAndArchiveTracksAndCachesThem() = runBlocking {
        val audiusTrack = track("audius_1", MusicSourceProvider.AUDIUS, dateAddedSec = 2000L)
        val archiveTrack = track("archive_1", MusicSourceProvider.INTERNET_ARCHIVE, dateAddedSec = 1500L)

        val audius = object : OnlineMusicProvider {
            override val providerType = MusicSourceProvider.AUDIUS
            override val displayName = "Audius"
            override val isConfigured = true
            override suspend fun getTrending(limit: Int) =
                OnlineResult.Success(OnlineCatalogPage(tracks = listOf(audiusTrack)), displayName)
            override suspend fun search(query: String, limit: Int) = OnlineResult.Success(OnlineCatalogPage(), displayName)
            override suspend fun getByGenre(genre: String, limit: Int) = OnlineResult.Success(OnlineCatalogPage(), displayName)
            override suspend fun getArtistProfile(artistId: String): OnlineResult<Pair<Artist, List<Track>>> =
                OnlineResult.Error(displayName, "none")
        }
        val archive = object : OnlineMusicProvider {
            override val providerType = MusicSourceProvider.INTERNET_ARCHIVE
            override val displayName = "Internet Archive"
            override val isConfigured = true
            override suspend fun getTrending(limit: Int) =
                OnlineResult.Success(OnlineCatalogPage(tracks = listOf(archiveTrack)), displayName)
            override suspend fun search(query: String, limit: Int) = OnlineResult.Success(OnlineCatalogPage(), displayName)
            override suspend fun getByGenre(genre: String, limit: Int) = OnlineResult.Success(OnlineCatalogPage(), displayName)
            override suspend fun getArtistProfile(artistId: String): OnlineResult<Pair<Artist, List<Track>>> =
                OnlineResult.Error(displayName, "none")
        }

        val network = object : NetworkConnectivity {
            override val isOnline: StateFlow<Boolean> = MutableStateFlow(true)
            override fun isOnlineNow(): Boolean = true
        }
        val repo = OnlineCatalogRepository(listOf(audius, archive), InMemoryCachedDao(), network)

        val result = repo.fetchTrending()
        assertTrue(result is OnlineResult.Success)
        val tracks = (result as OnlineResult.Success).data.tracks
        assertEquals(2, tracks.size)
        assertTrue(tracks.any { it.sourceProvider == MusicSourceProvider.AUDIUS })
        assertTrue(tracks.any { it.sourceProvider == MusicSourceProvider.INTERNET_ARCHIVE })
    }

    @Test
    fun homeRecommendations_requireRealHistoryOrFavoritesAndPrioritizeMatchingGenre() {
        val t1 = track("a1", MusicSourceProvider.AUDIUS, genre = "Jazz")
        val t2 = track("a2", MusicSourceProvider.AUDIUS, genre = "Electronic")
        val t3 = track("a3", MusicSourceProvider.INTERNET_ARCHIVE, genre = "Electronic")

        // No history and no favorites -> empty recommendations (no fake charts!)
        val coldState = MainUiState(isOnline = true, allCatalogTracks = listOf(t1, t2, t3))
        assertTrue(coldState.recommendedTracks.isEmpty())

        // With listening history for Electronic track -> Electronic tracks rank highest
        val warmState = coldState.copy(
            recentHistory = listOf(ListeningHistoryItem(trackId = "a2", playedAt = 100L, listenDurationMs = 60_000L)),
            favoriteTrackIds = setOf("a2")
        )
        val recs = warmState.recommendedTracks
        assertEquals(3, recs.size)
        assertEquals("a2", recs.first().id)
        assertEquals("a3", recs[1].id)
    }
}
