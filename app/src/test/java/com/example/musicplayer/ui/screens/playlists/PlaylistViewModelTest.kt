package com.example.musicplayer.ui.screens.playlists

import com.example.musicplayer.data.repository.PlaylistRepository
import com.example.musicplayer.data.repository.PlaylistRepositoryTest
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistViewModelTest {

    private fun sampleTrack(id: String, title: String, isDemo: Boolean = false) = Track(
        id = id,
        title = title,
        artist = "DJ",
        artistId = "a1",
        album = "Electronic",
        albumId = "alb1",
        durationMs = 200_000L,
        streamUrl = if (isDemo) "" else "https://stream.example.com/$id.mp3",
        isStreamable = !isDemo,
        isDemo = isDemo,
        sourceProvider = MusicSourceProvider.AUDIUS
    )

    @Test
    fun playlistViewModel_createAddReorderRenameAndDeleteFlow() = runBlocking {
        val dao = PlaylistRepositoryTest.InMemoryPlaylistDao()
        val repo = PlaylistRepository(dao)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = PlaylistViewModel(repo, externalScope = scope)

            vm.createPlaylist("Workout")
            val created = vm.playlists.first { it.isNotEmpty() }.first()
            assertEquals("Workout", created.name)
            assertTrue(vm.statusMessage.value?.contains("Workout") == true)

            val t1 = sampleTrack("audius_w1", "Run Fast")
            val t2 = sampleTrack("archive_w2", "Energy Peak")
            val demo = sampleTrack("demo_bad", "Fake", isDemo = true)

            vm.addTrack(created.id, t1)
            vm.addTrack(created.id, t2)
            vm.addTrack(created.id, demo)
            assertTrue(vm.statusMessage.value?.contains("DEMO") == true)

            vm.moveTrack(created.id, 0, 1)
            vm.renamePlaylist(created.id, "Gym Energy", "High BPM")

            val updated = repo.playlists.first().first()
            assertEquals("Gym Energy", updated.name)
            assertEquals("High BPM", updated.description)
            assertEquals(listOf("archive_w2", "audius_w1"), updated.trackIds)

            vm.removeTrack(created.id, "archive_w2")
            assertEquals(listOf("audius_w1"), repo.playlists.first().first().trackIds)

            vm.deletePlaylist(created.id)
            assertTrue(repo.playlists.first().isEmpty())

            vm.clearMessage()
            assertNull(vm.statusMessage.value)
        } finally {
            scope.cancel()
        }
    }
}
