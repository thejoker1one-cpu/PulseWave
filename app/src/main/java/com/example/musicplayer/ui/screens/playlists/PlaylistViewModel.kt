package com.example.musicplayer.ui.screens.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.musicplayer.data.repository.PlaylistRepository
import com.example.musicplayer.domain.model.Playlist
import com.example.musicplayer.domain.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Dedicated ViewModel encapsulating playlist CRUD and reordering logic.
 */
class PlaylistViewModel(
    private val playlistRepository: PlaylistRepository,
    externalScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope = externalScope ?: viewModelScope

    val playlists: StateFlow<List<Playlist>> = playlistRepository.playlists.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun createPlaylist(name: String, description: String = "", coverColorHex: Long = 0xFF1ED760) {
        scope.launch {
            playlistRepository.createPlaylist(name, description, coverColorHex)
            _statusMessage.value = "Плейлист «${name.trim().ifEmpty { "Новый плейлист" }}» создан."
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String, newDescription: String = "") {
        scope.launch {
            playlistRepository.renamePlaylist(playlistId, newName, newDescription)
            _statusMessage.value = "Плейлист переименован."
        }
    }

    fun deletePlaylist(playlistId: Long) {
        scope.launch {
            playlistRepository.deletePlaylist(playlistId)
            _statusMessage.value = "Плейлист удалён."
        }
    }

    fun addTrack(playlistId: Long, track: Track) {
        scope.launch {
            val added = playlistRepository.addTrackToPlaylist(playlistId, track)
            _statusMessage.value = if (added) {
                "Трек «${track.title}» добавлен в плейлист."
            } else if (track.isDemo) {
                "DEMO-треки нельзя добавлять в плейлисты."
            } else {
                "Трек уже есть в этом плейлисте."
            }
        }
    }

    fun removeTrack(playlistId: Long, trackId: String) {
        scope.launch {
            playlistRepository.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun moveTrack(playlistId: Long, fromIndex: Int, toIndex: Int) {
        scope.launch {
            playlistRepository.moveTrackInPlaylist(playlistId, fromIndex, toIndex)
        }
    }

    fun clearMessage() {
        _statusMessage.value = null
    }
}
