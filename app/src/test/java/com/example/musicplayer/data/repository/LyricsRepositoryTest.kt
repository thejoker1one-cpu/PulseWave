package com.example.musicplayer.data.repository

import com.example.musicplayer.data.local.dao.LyricsDao
import com.example.musicplayer.data.local.entities.LyricsEntity
import com.example.musicplayer.data.remote.LyricsLookupResult
import com.example.musicplayer.data.remote.LyricsRemoteProvider
import com.example.musicplayer.data.remote.NetworkConnectivity
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsRepositoryTest {

    private class FakeLyricsDao : LyricsDao {
        val map = linkedMapOf<String, LyricsEntity>()
        private val flow = MutableStateFlow<Map<String, LyricsEntity>>(emptyMap())
        override fun observeLyrics(trackId: String): Flow<LyricsEntity?> = flow.map { it[trackId] }
        override suspend fun getByTrackId(trackId: String): LyricsEntity? = map[trackId]
        override suspend fun upsert(lyrics: LyricsEntity) {
            map[lyrics.trackId] = lyrics
            flow.value = map.toMap()
        }
        override suspend fun updateOffset(trackId: String, offsetMs: Long, updatedAt: Long) {
            map[trackId]?.let {
                map[trackId] = it.copy(offsetMs = offsetMs, updatedAt = updatedAt)
                flow.value = map.toMap()
            }
        }
        override suspend fun deleteByTrackId(trackId: String) {
            map.remove(trackId)
            flow.value = map.toMap()
        }
    }

    private val track = Track(
        id = "audius_10",
        title = "Echoes",
        artist = "Nova",
        artistId = "u10",
        album = "Electronic",
        albumId = "a10",
        durationMs = 190_000L,
        streamUrl = "https://stream.example.com/10.mp3",
        isStreamable = true,
        sourceProvider = MusicSourceProvider.AUDIUS
    )

    @Test
    fun getOrFetchLyrics_cachesRemoteResultAndReusesOffline() = runBlocking {
        val dao = FakeLyricsDao()
        var remoteCalls = 0
        val online = MutableStateFlow(true)
        val network = object : NetworkConnectivity {
            override val isOnline: StateFlow<Boolean> = online
            override fun isOnlineNow(): Boolean = online.value
        }
        val provider = object : LyricsRemoteProvider {
            override suspend fun fetchLyrics(track: Track): LyricsLookupResult {
                remoteCalls++
                return LyricsLookupResult.Found(
                    rawText = "[00:05.00] Hello sky\n[00:10.00] Stars align",
                    isSynced = true,
                    sourceLabel = "LRCLIB (LRC)"
                )
            }
        }
        val repo = LyricsRepository(dao, provider, network)

        val first = repo.getOrFetchLyrics(track)
        assertTrue(first is LyricsLoadOutcome.Available)
        assertEquals(1, remoteCalls)
        assertTrue((first as LyricsLoadOutcome.Available).lyrics.isSynced)

        // Go offline -> must still load cached lyrics from Room without calling network
        online.value = false
        val second = repo.getOrFetchLyrics(track)
        assertTrue(second is LyricsLoadOutcome.Available)
        assertEquals(1, remoteCalls)
    }

    @Test
    fun manualLyricsAndOffset_persistAndMissingLyricsNeverFabricated() = runBlocking {
        val dao = FakeLyricsDao()
        val network = object : NetworkConnectivity {
            override val isOnline: StateFlow<Boolean> = MutableStateFlow(true)
            override fun isOnlineNow(): Boolean = true
        }
        val notFoundProvider = object : LyricsRemoteProvider {
            override suspend fun fetchLyrics(track: Track) = LyricsLookupResult.NotFound
        }
        val repo = LyricsRepository(dao, notFoundProvider, network)

        // Missing lyrics must return Unavailable (zero fabricated text!)
        assertTrue(repo.getOrFetchLyrics(track) is LyricsLoadOutcome.Unavailable)

        // Manual LRC save & offset update persist in Room
        val saved = repo.saveManualLyrics(track.id, "[00:08.00] Custom synced line")
        assertNotNull(saved)
        assertTrue(saved!!.isSynced)
        repo.updateSyncOffset(track.id, 750L)

        // Simulate restart with fresh repo instance backed by same Room DAO
        val restartedRepo = LyricsRepository(dao, notFoundProvider, network)
        val loaded = restartedRepo.getOrFetchLyrics(track)
        assertTrue(loaded is LyricsLoadOutcome.Available)
        assertEquals(750L, (loaded as LyricsLoadOutcome.Available).lyrics.offsetMs)
    }
}
