package com.example.musicplayer.domain.model

data class SpotifyUserProfile(
    val id: String = "",
    val displayName: String = "PulseWave",
    val email: String? = null,
    val country: String? = null,
    val product: String? = null,
    val avatarUrl: String? = null,
    val followersCount: Int = 0
) {
    val subscriptionLabel: String
        get() = when (product?.lowercase()) {
            "premium" -> "Spotify Premium"
            "student" -> "Spotify Premium Student"
            "duo" -> "Spotify Premium Duo"
            "family" -> "Spotify Premium Family"
            "free", "open" -> "Spotify Free"
            else -> if (id.isNotBlank()) "Spotify" else "Гость"
        }
}

data class SpotifyDevice(
    val id: String,
    val name: String,
    val type: String,
    val isActive: Boolean = false,
    val isRestricted: Boolean = false,
    val volumePercent: Int? = null
) {
    val typeLabelRu: String
        get() = when (type.lowercase()) {
            "smartphone" -> "Смартфон"
            "computer" -> "Компьютер"
            "tablet" -> "Планшет"
            "speaker" -> "Колонка"
            "tv" -> "Телевизор"
            "avr", "stb" -> "Ресивер"
            "automobile" -> "Автомобиль"
            "game_console" -> "Консоль"
            else -> "Устройство Spotify"
        }
}

data class SpotifyPlaybackContext(
    val type: String,
    val title: String,
    val uri: String? = null
) {
    val headerLabelRu: String
        get() = when (type.lowercase()) {
            "album" -> "ИЗ АЛЬБОМА"
            "playlist" -> "ИЗ ПЛЕЙЛИСТА"
            "artist" -> "ИСПОЛНИТЕЛЬ"
            "show" -> "ПОДКАСТ"
            "collection" -> "ЛЮБИМЫЕ ТРЕКИ"
            else -> "СЕЙЧАС ИГРАЕТ"
        }
}

data class SpotifyPodcastShow(
    val id: String,
    val name: String,
    val publisher: String,
    val description: String = "",
    val artworkUrl: String? = null,
    val totalEpisodes: Int = 0,
    val uri: String = ""
)

data class SpotifyRemotePlaylist(
    val id: String,
    val name: String,
    val description: String = "",
    val ownerName: String = "Spotify",
    val trackCount: Int = 0,
    val artworkUrl: String? = null,
    val uri: String = "",
    val accentColorHex: Long = 0xFF1ED760
)

data class SpotifyLibrarySnapshot(
    val popularAlbums: List<Album> = emptyList(),
    val newReleaseAlbums: List<Album> = emptyList(),
    val savedAlbums: List<Album> = emptyList(),
    val followedArtists: List<Artist> = emptyList(),
    val userPlaylists: List<SpotifyRemotePlaylist> = emptyList(),
    val likedTracks: List<Track> = emptyList(),
    val recentTracks: List<Track> = emptyList()
)
