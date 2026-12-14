package com.example.musicplayer.data.repository

import com.example.musicplayer.data.local.dao.PlaylistDao
import com.example.musicplayer.data.local.entities.PlaylistEntity
import com.example.musicplayer.data.local.entities.PlaylistTrackEntity
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistRepositoryTest {

    class InMemoryPlaylistDao : PlaylistDao {
        private var seq = 1L
        private val playlistsMap = linkedMapOf<Long, PlaylistEntity>()
        private val tracksList = mutableListOf<PlaylistTrackEntity>()
        private val playlistsFlow = MutableStateFlow<List<PlaylistEntity>>(emptyList())
        private val tracksFlow = MutableStateFlow<List<PlaylistTrackEntity>>(emptyList())

        override fun observePlaylists(): Flow<List<PlaylistEntity>> = playlistsFlow
        override suspend fun getPlaylistById(playlistId: Long): PlaylistEntity? = playlistsMap[playlistId]
        override fun observeTracksForPlaylist(playlistId: Long): Flow<List<PlaylistTrackEntity>> =
            tracksFlow.map { list -> list.filter { it.playlistId == playlistId }.sortedBy { it.position } }
        override suspend fun getTracksForPlaylistOnce(playlistId: Long): List<PlaylistTrackEntity> =
            tracksList.filter { it.playlistId == playlistId }.sortedBy { it.position }
        override fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackEntity>> = tracksFlow

        override suspend fun insertPlaylist(playlist: PlaylistEntity): Long {
            val id = if (playlist.id == 0L) seq++ else playlist.id
            playlistsMap[id] = playlist.copy(id = id)
            playlistsFlow.value = playlistsMap.values.toList()
            return id
        }
        override suspend fun updatePlaylist(playlist: PlaylistEntity) {
            playlistsMap[playlist.id] = playlist
            playlistsFlow.value = playlistsMap.values.toList()
        }
        override suspend fun renamePlaylist(playlistId: Long, name: String, description: String) {
            playlistsMap[playlistId]?.let {
                playlistsMap[playlistId] = it.copy(name = name, description = description)
                playlistsFlow.value = playlistsMap.values.toList()
            }
        }
        override suspend fun deletePlaylist(playlist: PlaylistEntity) = deletePlaylistById(playlist.id)
        override suspend fun deletePlaylistById(playlistId: Long) {
            playlistsMap.remove(playlistId)
            tracksList.removeAll { it.playlistId == playlistId }
            playlistsFlow.value = playlistsMap.values.toList()
            tracksFlow.value = tracksList.toList()
        }
        override suspend fun insertTrackToPlaylist(item: PlaylistTrackEntity): Long {
            if (tracksList.any { it.playlistId == item.playlistId && it.trackId == item.trackId }) return -1L
            tracksList.add(item)
            tracksFlow.value = tracksList.toList()
            return 1L
        }
        override suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
            tracksList.removeAll { it.playlistId == playlistId && it.trackId == trackId }
            tracksFlow.value = tracksList.toList()
        }
        override suspend fun getMaxPosition(playlistId: Long): Int =
            tracksList.filter { it.playlistId == playlistId }.maxOfOrNull { it.position } ?: -1
        override suspend fun updateTrackPosition(playlistId: Long, trackId: String, position: Int) {
            val idx = tracksList.indexOfFirst { it.playlistId == playlistId && it.trackId == trackId }
            if (idx >= 0) {
                tracksList[idx] = tracksList[idx].copy(position = position)
                tracksFlow.value = tracksList.toList()
            }
        }
    }

    private fun track(id: String, isDemo: Boolean = false) = Track(
        id = id,
        title = "Track $id",
        artist = "Artist",
        artistId = "art_1",
        album = "Album",
        albumId = "alb_1",
        durationMs = 180_000L,
        isDemo = isDemo,
        streamUrl = if (isDemo) "" else "https://stream.example.com/$id.mp3",
        isStreamable = !isDemo,
        sourceProvider = MusicSourceProvider.AUDIUS
    )

    @Test
    fun crudReorderPersistenceAndDemoRejection() = runBlocking {
        val dao = InMemoryPlaylistDao()
        val repo = PlaylistRepository(dao)

        val plId = repo.createPlaylist("Road Trip", "Night drive")
        assertTrue(repo.addTrackToPlaylist(plId, track("t1")))
        assertTrue(repo.addTrackToPlaylist(plId, track("t2")))
        assertTrue(repo.addTrackToPlaylist(plId, track("t3")))

        // DEMO track MUST be rejected
        assertFalse(repo.addTrackToPlaylist(plId, track("demo_1", isDemo = true)))

        // Reorder t3 (index 2) -> index 0
        assertTrue(repo.moveTrackInPlaylist(plId, fromIndex = 2, toIndex = 0))

        // Rename playlist
        repo.renamePlaylist(plId, "Late Night Mix", "Updated")

        // Simulate app restart with a fresh PlaylistRepository reading same Room DAO
        val restartedRepo = PlaylistRepository(dao)
        val restored = restartedRepo.playlists.first().first { it.id == plId }
        assertEquals("Late Night Mix", restored.name)
        assertEquals(listOf("t3", "t1", "t2"), restored.trackIds)

        // Remove middle track & verify order remains intact
        restartedRepo.removeTrackFromPlaylist(plId, "t1")
        assertEquals(listOf("t3", "t2"), restartedRepo.playlists.first().first().trackIds)

        // Delete playlist
        restartedRepo.deletePlaylist(plId)
        assertTrue(restartedRepo.playlists.first().isEmpty())
    }
}
