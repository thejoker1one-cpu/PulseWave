package com.example.musicplayer.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.musicplayer.R

sealed class AppDestination(val route: String) {
    data object Home : AppDestination("home")
    data object Search : AppDestination("search")
    data object Library : AppDestination("library")
    data object Ai : AppDestination("ai")

    data object Player : AppDestination("player")
    data object Lyrics : AppDestination("lyrics")
    data object Settings : AppDestination("settings")
    data object Profile : AppDestination("profile")
    data object Favorites : AppDestination("favorites")
    data object History : AppDestination("history")
    data object Playlists : AppDestination("playlists")
    data object SmartPlaylists : AppDestination("smart_playlists")
    data object Duplicates : AppDestination("duplicates")
    data object Downloads : AppDestination("downloads")

    data object SearchDetail : AppDestination("search_detail/{filter}") {
        fun createRoute(filter: String) = "search_detail/$filter"
    }

    data object ArtistDetail : AppDestination("artist/{artistId}") {
        fun createRoute(artistId: String) = "artist/${android.net.Uri.encode(artistId)}"
    }

    data object PlaylistDetail : AppDestination("playlist/{playlistId}") {
        fun createRoute(playlistId: Long) = "playlist/$playlistId"
    }

    data object SmartPlaylistDetail : AppDestination("smart_playlist/{smartId}") {
        fun createRoute(smartId: String) = "smart_playlist/$smartId"
    }
}

enum class BottomNavTab(
    val route: String,
    @param:StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(
        route = AppDestination.Home.route,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    SEARCH(
        route = AppDestination.Search.route,
        labelRes = R.string.nav_search,
        selectedIcon = Icons.Rounded.Search,
        unselectedIcon = Icons.Outlined.Search
    ),
    LIBRARY(
        route = AppDestination.Library.route,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Rounded.LibraryMusic,
        unselectedIcon = Icons.Outlined.LibraryMusic
    ),
    AI(
        route = AppDestination.Ai.route,
        labelRes = R.string.nav_ai,
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome
    )
}
