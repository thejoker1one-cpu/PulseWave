package com.example.musicplayer.data.remote

import com.example.musicplayer.domain.model.Album
import com.example.musicplayer.domain.model.Artist
import com.example.musicplayer.domain.model.MusicSourceProvider
import com.example.musicplayer.domain.model.RegionTag
import com.example.musicplayer.domain.model.SpotifyLibrarySnapshot
import com.example.musicplayer.domain.model.SpotifyPodcastShow
import com.example.musicplayer.domain.model.SpotifyRemotePlaylist
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.utils.AppLogger
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/**
 * Pure JSON parser for official Spotify Web API responses (`/v1/search`, `/v1/me/top/tracks`,
 * `/v1/me/tracks`, `/v1/me/albums`, `/v1/me/following`, `/v1/me/playlists`,
 * `/v1/browse/new-releases`, `/v1/me/player/recently-played`, `/v1/artists/{id}/top-tracks`).
 */
object SpotifyResponseParser {

    fun parseSearchTracks(json: String): List<Track> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val items = root.getAsJsonObject("tracks")?.getAsJsonArray("items") ?: return emptyList()
        return items.mapNotNull { el -> if (el.isJsonObject) parseTrackObject(el.asJsonObject) else null }
    }

    fun parseSearchArtists(json: String): List<Artist> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val items = root.getAsJsonObject("artists")?.getAsJsonArray("items") ?: return emptyList()
        return items.mapNotNull { el -> if (el.isJsonObject) parseArtistObject(el.asJsonObject) else null }
    }

    fun parseSearchAlbums(json: String): List<Album> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val items = root.getAsJsonObject("albums")?.getAsJsonArray("items") ?: return emptyList()
        return items.mapNotNull { el -> if (el.isJsonObject) parseAlbumObject(el.asJsonObject) else null }
    }

    fun parseSearchPlaylists(json: String): List<SpotifyRemotePlaylist> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val items = root.getAsJsonObject("playlists")?.getAsJsonArray("items") ?: return emptyList()
        return items.mapNotNull { el -> if (el.isJsonObject) parseRemotePlaylistObject(el.asJsonObject) else null }
    }

    fun parseSearchShows(json: String): List<SpotifyPodcastShow> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val items = root.getAsJsonObject("shows")?.getAsJsonArray("items") ?: return emptyList()
        return items.mapNotNull { el -> if (el.isJsonObject) parsePodcastShowObject(el.asJsonObject) else null }
    }

    fun parseNewReleasesAlbums(json: String): List<Album> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val items = root.getAsJsonObject("albums")?.getAsJsonArray("items") ?: return emptyList()
        return items.mapNotNull { el -> if (el.isJsonObject) parseAlbumObject(el.asJsonObject) else null }
    }

    fun parseSavedAlbums(json: String): List<Album> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val items = root.getAsJsonArray("items") ?: return emptyList()
        return items.mapNotNull { el ->
            if (!el.isJsonObject) return@mapNotNull null
            val albumObj = el.asJsonObject.getAsJsonObject("album") ?: el.asJsonObject
            parseAlbumObject(albumObj)
        }
    }

    fun parseFollowedArtists(json: String): List<Artist> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val items = root.getAsJsonObject("artists")?.getAsJsonArray("items") ?: return emptyList()
        return items.mapNotNull { el -> if (el.isJsonObject) parseArtistObject(el.asJsonObject) else null }
    }

    fun parseUserPlaylists(json: String): List<SpotifyRemotePlaylist> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val items = root.getAsJsonArray("items") ?: return emptyList()
        return items.mapNotNull { el -> if (el.isJsonObject) parseRemotePlaylistObject(el.asJsonObject) else null }
    }

    fun parseArtistAlbums(json: String): List<Album> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val items = root.getAsJsonArray("items") ?: return emptyList()
        return items.mapNotNull { el -> if (el.isJsonObject) parseAlbumObject(el.asJsonObject) else null }
    }

    /**
     * Normalizes genre/mood queries (including slashed categories like "Hip-Hop/Rap",
     * "R&B/Soul", and Russian genre names) into reliable Spotify Web API search queries.
     */
    fun normalizeSearchQuery(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return ""
        val lower = cleaned.lowercase().removePrefix("genre:").trim()
        val mapped = when (lower) {
            "hip-hop/rap", "hip-hop", "hip hop", "хип-хоп", "рэп", "rap" -> "hip hop rap hits"
            "r&b/soul", "r&b", "rnb", "soul", "рнб" -> "rnb soul hits"
            "electronic", "электроника", "edm" -> "electronic dance hits"
            "pop", "поп", "попса" -> "pop hits"
            "rock", "рок" -> "rock hits"
            "house", "хаус" -> "deep house music"
            "ambient", "эмбиент" -> "ambient atmospheric"
            "jazz", "джаз" -> "jazz classics"
            "classical", "классика" -> "classical orchestra piano"
            "lo-fi", "lofi", "лоу-фай", "лоуфай" -> "lofi chill beats"
            "chill", "чилл", "релакс" -> "chill vibes lounge"
            "workout", "тренировка", "спорт" -> "workout gym motivation"
            "focus", "фокус", "учёба", "учеба" -> "deep focus study instrumental"
            "acoustic", "акустика", "sad", "грусть" -> "acoustic songs"
            "фонк", "phonk" -> "drift phonk"
            "инди", "indie" -> "indie alternative"
            "метал", "metal" -> "heavy metal rock"
            "к-поп", "k-pop", "kpop" -> "k-pop hits"
            else -> cleaned
                .removePrefix("genre:")
                .replace("/", " ")
                .replace("&", " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
        return mapped
    }

    fun parseItemsTracks(json: String, wrappedInTrackField: Boolean = false): List<Track> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val items = root.getAsJsonArray("items") ?: return emptyList()
        return items.mapNotNull { el ->
            if (!el.isJsonObject) return@mapNotNull null
            val wrapper = el.asJsonObject
            val obj = if (wrappedInTrackField) {
                wrapper.get("track")?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: wrapper.get("item")?.takeIf { it.isJsonObject }?.asJsonObject
            } else {
                wrapper
            }
            obj?.let { parseTrackObject(it) }
        }
    }

    fun parseTopTracksArray(json: String): List<Track> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val tracks = root.getAsJsonArray("tracks") ?: return emptyList()
        return tracks.mapNotNull { el -> if (el.isJsonObject) parseTrackObject(el.asJsonObject) else null }
    }

    fun parseItemsArtists(json: String): List<Artist> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val items = root.getAsJsonArray("items") ?: return emptyList()
        return items.mapNotNull { el -> if (el.isJsonObject) parseArtistObject(el.asJsonObject) else null }
    }

    fun parseSingleArtist(json: String): Artist? {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return null
        return parseArtistObject(root)
    }

    fun parseAlbumTracks(json: String, album: Album? = null): List<Track> {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val items = root.getAsJsonArray("items") ?: return emptyList()
        return items.mapNotNull { el ->
            if (!el.isJsonObject) return@mapNotNull null
            val obj = el.asJsonObject
            parseTrackObject(obj, fallbackAlbum = album)
        }
    }

    internal fun parseTrackObject(obj: JsonObject, fallbackAlbum: Album? = null): Track? {
        val rawId = obj.get("id")?.asStringOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val title = obj.get("name")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val durationMs = obj.get("duration_ms")?.asLongOrDefault(0L) ?: 0L
        if (durationMs < 5_000L) return null
        val isLocal = obj.get("is_local")?.asBooleanOrDefault(false) ?: false
        if (isLocal) return null

        val uri = obj.get("uri")?.asStringOrNull()?.takeIf { it.startsWith("spotify:track:") }
            ?: "spotify:track:$rawId"

        val artistsArr = obj.getAsJsonArray("artists")
        val primaryArtistObj = artistsArr?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
        val rawArtistId = primaryArtistObj?.get("id")?.asStringOrNull().orEmpty()
        val artistNames = artistsArr?.mapNotNull { el ->
            if (el.isJsonObject) el.asJsonObject.get("name")?.asStringOrNull()?.trim() else null
        }?.filter { it.isNotEmpty() }?.joinToString(", ").orEmpty()
            .ifBlank { fallbackAlbum?.artistName ?: "Spotify Artist" }

        val albumObj = obj.getAsJsonObject("album")
        val rawAlbumId = albumObj?.get("id")?.asStringOrNull().orEmpty()
        val albumTitle = albumObj?.get("name")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() }
            ?: fallbackAlbum?.title
            ?: title
        val artworkUrl = albumObj?.getAsJsonArray("images")
            ?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
            ?.get("url")?.asStringOrNull()
            ?: fallbackAlbum?.artworkUri

        val (mood, bpm, energy) = LicenseValidator.estimateAudioProfile("Pop", null)
        val (accent, secondary) = LicenseValidator.accentPairForKey("$artistNames:$albumTitle")

        return Track(
            id = "spotify_$rawId",
            title = title,
            artist = artistNames,
            artistId = if (rawArtistId.isNotBlank()) "spotify_artist_$rawArtistId" else "spotify_artist_${artistNames.hashCode()}",
            album = albumTitle,
            albumId = when {
                rawAlbumId.isNotBlank() -> "spotify_alb_$rawAlbumId"
                fallbackAlbum != null -> fallbackAlbum.id
                else -> "spotify_alb_$rawId"
            },
            durationMs = durationMs,
            genre = "Spotify",
            mood = mood,
            tempoBpm = bpm,
            energy = energy,
            isDemo = false,
            accentColorHex = accent,
            secondaryColorHex = secondary,
            regionTag = RegionTag.WORLD,
            streamUrl = uri,
            downloadUrl = null,
            isStreamable = true,
            isDownloadable = false,
            artworkUrl = artworkUrl,
            sourceProvider = MusicSourceProvider.SPOTIFY,
            licenseName = "Spotify Premium"
        )
    }

    private fun parseAlbumObject(obj: JsonObject): Album? {
        val rawId = obj.get("id")?.asStringOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val title = obj.get("name")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val artistsArr = obj.getAsJsonArray("artists")
        val primaryArtistObj = artistsArr?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
        val rawArtistId = primaryArtistObj?.get("id")?.asStringOrNull().orEmpty()
        val artistNames = artistsArr?.mapNotNull { el ->
            if (el.isJsonObject) el.asJsonObject.get("name")?.asStringOrNull()?.trim() else null
        }?.filter { it.isNotEmpty() }?.joinToString(", ").orEmpty().ifBlank { "Spotify Artist" }
        val releaseDate = obj.get("release_date")?.asStringOrNull().orEmpty()
        val year = releaseDate.take(4).toIntOrNull() ?: 0
        val trackCount = obj.get("total_tracks")?.asIntOrDefault(0) ?: 0
        val artworkUrl = obj.getAsJsonArray("images")
            ?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
            ?.get("url")?.asStringOrNull()
        val (accent, _) = LicenseValidator.accentPairForKey("$artistNames:$title")

        return Album(
            id = "spotify_alb_$rawId",
            title = title,
            artistName = artistNames,
            artistId = if (rawArtistId.isNotBlank()) "spotify_artist_$rawArtistId" else "spotify_artist_${artistNames.hashCode()}",
            year = year,
            trackCount = trackCount,
            artworkUri = artworkUrl,
            isDemo = false,
            accentColorHex = accent
        )
    }

    private fun parseRemotePlaylistObject(obj: JsonObject): SpotifyRemotePlaylist? {
        val rawId = obj.get("id")?.asStringOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val name = obj.get("name")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val description = obj.get("description")?.asStringOrNull()?.trim().orEmpty()
        val ownerName = obj.getAsJsonObject("owner")?.get("display_name")?.asStringOrNull()?.trim()
            ?.takeIf { it.isNotEmpty() } ?: "Spotify"
        val trackCount = obj.getAsJsonObject("tracks")?.get("total")?.asIntOrDefault(0) ?: 0
        val artworkUrl = obj.getAsJsonArray("images")
            ?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
            ?.get("url")?.asStringOrNull()
        val uri = obj.get("uri")?.asStringOrNull()?.takeIf { it.startsWith("spotify:playlist:") }
            ?: "spotify:playlist:$rawId"
        val (accent, _) = LicenseValidator.accentPairForKey(name)

        return SpotifyRemotePlaylist(
            id = rawId,
            name = name,
            description = description,
            ownerName = ownerName,
            trackCount = trackCount,
            artworkUrl = artworkUrl,
            uri = uri,
            accentColorHex = accent
        )
    }

    private fun parsePodcastShowObject(obj: JsonObject): SpotifyPodcastShow? {
        val rawId = obj.get("id")?.asStringOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val name = obj.get("name")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val publisher = obj.get("publisher")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: "Spotify Podcasts"
        val description = obj.get("description")?.asStringOrNull()?.trim().orEmpty()
        val totalEpisodes = obj.get("total_episodes")?.asIntOrDefault(0) ?: 0
        val artworkUrl = obj.getAsJsonArray("images")
            ?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
            ?.get("url")?.asStringOrNull()
        val uri = obj.get("uri")?.asStringOrNull()?.takeIf { it.startsWith("spotify:show:") }
            ?: "spotify:show:$rawId"

        return SpotifyPodcastShow(
            id = rawId,
            name = name,
            publisher = publisher,
            description = description,
            artworkUrl = artworkUrl,
            totalEpisodes = totalEpisodes,
            uri = uri
        )
    }

    private fun parseArtistObject(obj: JsonObject): Artist? {
        val rawId = obj.get("id")?.asStringOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val name = obj.get("name")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val followers = obj.getAsJsonObject("followers")?.get("total")?.asIntOrDefault(0) ?: 0
        val genre = obj.getAsJsonArray("genres")?.firstOrNull()?.asStringOrNull()?.trim().orEmpty()
        val avatarUrl = obj.getAsJsonArray("images")
            ?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
            ?.get("url")?.asStringOrNull()
        val (accent, secondary) = LicenseValidator.accentPairForKey(name)
        val stats = if (followers > 0) formatFollowers(followers) else ""

        return Artist(
            id = "spotify_artist_$rawId",
            name = name,
            country = "",
            genre = genre,
            bio = "",
            region = RegionTag.WORLD,
            isDemo = false,
            accentColorHex = accent,
            secondaryColorHex = secondary,
            monthlyListenersLabel = stats,
            artworkUrl = avatarUrl,
            sourceProvider = MusicSourceProvider.SPOTIFY,
            followerCount = followers
        )
    }

    private fun formatFollowers(count: Int): String = when {
        count >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM подписч.", count / 1_000_000f)
        count >= 1_000 -> "${count / 1_000}K подписч."
        else -> "$count подписч."
    }

    private fun JsonElement.asStringOrNull(): String? =
        if (isJsonNull || !isJsonPrimitive) null else runCatching { asString }.getOrNull()

    private fun JsonElement.asBooleanOrDefault(default: Boolean): Boolean =
        if (isJsonNull || !isJsonPrimitive) default else runCatching { asBoolean }.getOrDefault(default)

    private fun JsonElement.asLongOrDefault(default: Long): Long =
        if (isJsonNull || !isJsonPrimitive) default else runCatching { asLong }.getOrDefault(default)

    private fun JsonElement.asIntOrDefault(default: Int): Int =
        if (isJsonNull || !isJsonPrimitive) default else runCatching { asInt }.getOrDefault(default)
}

/**
 * Official Spotify Web API music provider authenticated via user's Spotify Premium / Student PKCE OAuth.
 * Active automatically once the user connects their Spotify account.
 */
class SpotifyMusicProvider(
    private val httpClient: OkHttpClient,
    private val authManager: SpotifyAuthManager
) : OnlineMusicProvider {

    override val providerType: MusicSourceProvider = MusicSourceProvider.SPOTIFY
    override val displayName: String = "Spotify"
    override val isConfigured: Boolean
        get() = authManager.isConnected

    override suspend fun getTrending(limit: Int): OnlineResult<OnlineCatalogPage> =
        withContext(Dispatchers.IO) {
            if (authManager.getValidAccessToken() == null) {
                return@withContext OnlineResult.Error(displayName, "Требуется вход в Spotify.")
            }
            try {
                // Spotify Web API 2026 Dev Mode enforces limit <= 10 on /v1/search!
                // Paginate with limit=10 across diverse global queries in parallel for a rich world catalog.
                coroutineScope {
                    val globalBatch1 = async { searchTracksAndArtistsPage("year:2025-2026", offset = 0) }
                    val globalBatch2 = async { searchTracksAndArtistsPage("year:2025-2026", offset = 10) }
                    val globalBatch3 = async { searchTracksAndArtistsPage("top hits pop", offset = 0) }
                    val globalBatch4 = async { searchTracksAndArtistsPage("hip hop electronic", offset = 0) }
                    val topTracksDeferred = async {
                        runCatching {
                            SpotifyResponseParser.parseItemsTracks(
                                getJsonWithRetry("https://api.spotify.com/v1/me/top/tracks?limit=10&time_range=short_term")
                            )
                        }.getOrDefault(emptyList())
                    }
                    val topArtistsDeferred = async {
                        runCatching {
                            SpotifyResponseParser.parseItemsArtists(
                                getJsonWithRetry("https://api.spotify.com/v1/me/top/artists?limit=10&time_range=medium_term")
                            )
                        }.getOrDefault(emptyList())
                    }

                    val (t1, a1) = globalBatch1.await()
                    val (t2, a2) = globalBatch2.await()
                    val (t3, a3) = globalBatch3.await()
                    val (t4, a4) = globalBatch4.await()
                    val topTracks = topTracksDeferred.await()
                    val topArtists = topArtistsDeferred.await()

                    val combinedTracks = (t1 + t2 + t3 + t4 + topTracks)
                        .distinctBy { it.id }
                        .take(50)
                    val combinedArtists = (topArtists + a1 + a2 + a3 + a4)
                        .distinctBy { it.id }
                        .take(30)

                    AppLogger.i("SpotifyAPI", "getTrending loaded: tracks=${combinedTracks.size}, artists=${combinedArtists.size}")
                    OnlineResult.Success(
                        data = OnlineCatalogPage(tracks = combinedTracks, artists = combinedArtists),
                        providerName = displayName
                    )
                }
            } catch (e: Throwable) {
                AppLogger.w("SpotifyAPI", "getTrending failed: ${e.message}")
                OnlineResult.Error(displayName, "Не удалось загрузить каталог Spotify.")
            }
        }

    private suspend fun searchTracksAndArtistsPage(query: String, offset: Int): Pair<List<Track>, List<Artist>> {
        return runCatching {
            val url = "https://api.spotify.com/v1/search".toHttpUrl().newBuilder()
                .addQueryParameter("q", query)
                .addQueryParameter("type", "track,artist")
                .addQueryParameter("limit", SPOTIFY_SEARCH_MAX_LIMIT.toString())
                .addQueryParameter("offset", offset.toString())
                .build()
            val body = getJsonWithRetry(url.toString())
            SpotifyResponseParser.parseSearchTracks(body) to SpotifyResponseParser.parseSearchArtists(body)
        }.getOrDefault(emptyList<Track>() to emptyList())
    }

    /**
     * Loads user's Spotify library collections, distinct Popular Albums, and New Releases
     * using 2026 Spotify Development Mode compliant endpoints and `limit=10` pagination.
     */
    suspend fun fetchLibrarySnapshot(): SpotifyLibrarySnapshot = withContext(Dispatchers.IO) {
        if (authManager.getValidAccessToken() == null) return@withContext SpotifyLibrarySnapshot()
        coroutineScope {
            // /v1/browse/new-releases was removed in 2026 Dev Mode -> use paginated album search for 2025-2026 releases!
            val newReleases1Def = async {
                runCatching {
                    val url = "https://api.spotify.com/v1/search".toHttpUrl().newBuilder()
                        .addQueryParameter("q", "year:2026")
                        .addQueryParameter("type", "album")
                        .addQueryParameter("limit", SPOTIFY_SEARCH_MAX_LIMIT.toString())
                        .addQueryParameter("offset", "0")
                        .build()
                    SpotifyResponseParser.parseSearchAlbums(getJsonWithRetry(url.toString()))
                }.getOrDefault(emptyList())
            }
            val newReleases2Def = async {
                runCatching {
                    val url = "https://api.spotify.com/v1/search".toHttpUrl().newBuilder()
                        .addQueryParameter("q", "year:2025")
                        .addQueryParameter("type", "album")
                        .addQueryParameter("limit", SPOTIFY_SEARCH_MAX_LIMIT.toString())
                        .addQueryParameter("offset", "0")
                        .build()
                    SpotifyResponseParser.parseSearchAlbums(getJsonWithRetry(url.toString()))
                }.getOrDefault(emptyList())
            }
            val popularAlbumsDef = async {
                runCatching {
                    val url = "https://api.spotify.com/v1/search".toHttpUrl().newBuilder()
                        .addQueryParameter("q", "album hits pop hip hop")
                        .addQueryParameter("type", "album")
                        .addQueryParameter("limit", SPOTIFY_SEARCH_MAX_LIMIT.toString())
                        .addQueryParameter("offset", "0")
                        .build()
                    SpotifyResponseParser.parseSearchAlbums(getJsonWithRetry(url.toString()))
                }.getOrDefault(emptyList())
            }
            val savedAlbumsDef = async {
                runCatching {
                    SpotifyResponseParser.parseSavedAlbums(
                        getJsonWithRetry("https://api.spotify.com/v1/me/albums?limit=20")
                    )
                }.getOrDefault(emptyList())
            }
            val followedArtistsDef = async {
                runCatching {
                    SpotifyResponseParser.parseFollowedArtists(
                        getJsonWithRetry("https://api.spotify.com/v1/me/following?type=artist&limit=20")
                    )
                }.getOrElse {
                    runCatching {
                        SpotifyResponseParser.parseItemsArtists(
                            getJsonWithRetry("https://api.spotify.com/v1/me/top/artists?limit=15&time_range=medium_term")
                        )
                    }.getOrDefault(emptyList())
                }
            }
            val userPlaylistsDef = async {
                runCatching {
                    SpotifyResponseParser.parseUserPlaylists(
                        getJsonWithRetry("https://api.spotify.com/v1/me/playlists?limit=20")
                    )
                }.getOrDefault(emptyList())
            }
            val likedTracksDef = async {
                runCatching {
                    SpotifyResponseParser.parseItemsTracks(
                        getJsonWithRetry("https://api.spotify.com/v1/me/tracks?limit=25"),
                        wrappedInTrackField = true
                    )
                }.getOrDefault(emptyList())
            }
            val recentTracksDef = async {
                runCatching {
                    SpotifyResponseParser.parseItemsTracks(
                        getJsonWithRetry("https://api.spotify.com/v1/me/player/recently-played?limit=15"),
                        wrappedInTrackField = true
                    )
                }.getOrDefault(emptyList())
            }

            val newReleases = (newReleases1Def.await() + newReleases2Def.await()).distinctBy { it.id }
            val savedAlbums = savedAlbumsDef.await()
            val searchedPopAlbums = popularAlbumsDef.await()
            val followedArtists = followedArtistsDef.await()
            val userPlaylists = userPlaylistsDef.await()
            val likedTracks = likedTracksDef.await()
            val recentTracks = recentTracksDef.await()

            val fullPopularAlbums = (
                searchedPopAlbums.filter { it.trackCount >= 4 || it.trackCount == 0 } +
                    newReleases.filter { it.trackCount >= 4 } +
                    searchedPopAlbums
                ).distinctBy { it.id }

            AppLogger.i(
                "SpotifyAPI",
                "Snapshot: popAlbums=${fullPopularAlbums.size}, newRel=${newReleases.size}, " +
                    "savedAlb=${savedAlbums.size}, artists=${followedArtists.size}, " +
                    "playlists=${userPlaylists.size}, liked=${likedTracks.size}, recent=${recentTracks.size}"
            )

            SpotifyLibrarySnapshot(
                popularAlbums = fullPopularAlbums,
                newReleaseAlbums = newReleases,
                savedAlbums = savedAlbums,
                followedArtists = followedArtists,
                userPlaylists = userPlaylists,
                likedTracks = likedTracks,
                recentTracks = recentTracks
            )
        }
    }

    /**
     * Syncs a track's Liked state with the user's Spotify account using 2026 `/v1/me/library`
     * with fallback to legacy `/v1/me/tracks`.
     */
    suspend fun setTrackSaved(trackId: String, saved: Boolean): Boolean = withContext(Dispatchers.IO) {
        val rawId = trackId.removePrefix("spotify_")
        if (rawId.isBlank() || !trackId.startsWith("spotify_")) return@withContext false
        val token = authManager.getValidAccessToken() ?: return@withContext false
        val emptyBody = ByteArray(0).toRequestBody(null)

        val newUrl = "https://api.spotify.com/v1/me/library?uris=spotify:track:$rawId"
        val newReq = Request.Builder()
            .url(newUrl)
            .header("Authorization", "Bearer $token")
            .let { if (saved) it.put(emptyBody) else it.delete(emptyBody) }
            .build()
        val okNew = runCatching {
            httpClient.newCall(newReq).execute().use { it.code in 200..299 }
        }.getOrDefault(false)
        if (okNew) return@withContext true

        val legacyUrl = "https://api.spotify.com/v1/me/tracks?ids=$rawId"
        val legacyReq = Request.Builder()
            .url(legacyUrl)
            .header("Authorization", "Bearer $token")
            .let { if (saved) it.put(emptyBody) else it.delete(emptyBody) }
            .build()
        runCatching {
            httpClient.newCall(legacyReq).execute().use { it.code in 200..299 }
        }.getOrDefault(false)
    }

    suspend fun fetchArtistAlbums(artistId: String, artistName: String? = null): List<Album> = withContext(Dispatchers.IO) {
        if (authManager.getValidAccessToken() == null) return@withContext emptyList()
        val rawId = artistId.removePrefix("spotify_artist_")
        val direct = if (rawId.isNotBlank() && !rawId.startsWith("-") && rawId.length >= 10) {
            runCatching {
                SpotifyResponseParser.parseArtistAlbums(
                    getJsonWithRetry("https://api.spotify.com/v1/artists/$rawId/albums?include_groups=album,single&limit=$SPOTIFY_SEARCH_MAX_LIMIT")
                )
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        if (direct.isNotEmpty()) return@withContext direct.distinctBy { it.title.lowercase() }

        val fallbackName = artistName?.split(",")?.firstOrNull()?.trim().orEmpty()
        if (fallbackName.isEmpty()) return@withContext emptyList()
        runCatching {
            val url = "https://api.spotify.com/v1/search".toHttpUrl().newBuilder()
                .addQueryParameter("q", fallbackName)
                .addQueryParameter("type", "album")
                .addQueryParameter("limit", SPOTIFY_SEARCH_MAX_LIMIT.toString())
                .build()
            val allFound = SpotifyResponseParser.parseSearchAlbums(getJsonWithRetry(url.toString()))
            allFound.filter { it.artistName.contains(fallbackName, ignoreCase = true) }
                .ifEmpty { allFound.take(8) }
        }.getOrDefault(emptyList()).distinctBy { it.id }
    }

    suspend fun fetchAlbumTracks(album: Album): List<Track> = withContext(Dispatchers.IO) {
        val rawId = album.id.removePrefix("spotify_alb_")
        if (rawId.isBlank()) return@withContext emptyList()
        if (authManager.getValidAccessToken() == null) return@withContext emptyList()
        runCatching {
            SpotifyResponseParser.parseAlbumTracks(
                json = getJsonWithRetry("https://api.spotify.com/v1/albums/$rawId/tracks?limit=20"),
                album = album
            )
        }.getOrElse {
            runCatching {
                SpotifyResponseParser.parseAlbumTracks(
                    json = getJsonWithRetry("https://api.spotify.com/v1/albums/$rawId/tracks?limit=$SPOTIFY_SEARCH_MAX_LIMIT"),
                    album = album
                )
            }.getOrDefault(emptyList())
        }
    }

    suspend fun fetchRemotePlaylistTracks(playlistId: String): List<Track> = withContext(Dispatchers.IO) {
        if (playlistId.isBlank()) return@withContext emptyList()
        if (authManager.getValidAccessToken() == null) return@withContext emptyList()
        // Spotify 2026 uses /v1/playlists/{id}/items (fall back to legacy /tracks if needed)
        runCatching {
            SpotifyResponseParser.parseItemsTracks(
                json = getJsonWithRetry("https://api.spotify.com/v1/playlists/$playlistId/items?limit=20"),
                wrappedInTrackField = true
            )
        }.getOrElse {
            runCatching {
                SpotifyResponseParser.parseItemsTracks(
                    json = getJsonWithRetry("https://api.spotify.com/v1/playlists/$playlistId/tracks?limit=20"),
                    wrappedInTrackField = true
                )
            }.getOrDefault(emptyList())
        }
    }

    override suspend fun search(query: String, limit: Int): OnlineResult<OnlineCatalogPage> =
        withContext(Dispatchers.IO) {
            val normalized = SpotifyResponseParser.normalizeSearchQuery(query)
            if (normalized.isEmpty()) return@withContext OnlineResult.Success(OnlineCatalogPage(), displayName)
            if (authManager.getValidAccessToken() == null) {
                return@withContext OnlineResult.Error(displayName, "Требуется вход в Spotify.")
            }
            try {
                // Spotify Web API 2026 Dev Mode strictly caps /v1/search limit to 10!
                // Fetch page 0 (offset=0) + page 1 (offset=10) in parallel for rich 20-track results!
                val pageSize = limit.coerceIn(1, SPOTIFY_SEARCH_MAX_LIMIT)
                coroutineScope {
                    val page0Def = async {
                        val musicUrl = "https://api.spotify.com/v1/search".toHttpUrl().newBuilder()
                            .addQueryParameter("q", normalized)
                            .addQueryParameter("type", "track,artist,album,playlist")
                            .addQueryParameter("limit", pageSize.toString())
                            .addQueryParameter("offset", "0")
                            .build()
                        getJsonWithRetry(musicUrl.toString())
                    }
                    val page1Def = async {
                        runCatching {
                            val nextUrl = "https://api.spotify.com/v1/search".toHttpUrl().newBuilder()
                                .addQueryParameter("q", normalized)
                                .addQueryParameter("type", "track")
                                .addQueryParameter("limit", pageSize.toString())
                                .addQueryParameter("offset", pageSize.toString())
                                .build()
                            getJsonWithRetry(nextUrl.toString())
                        }.getOrNull()
                    }
                    val showsDef = async {
                        runCatching {
                            val showUrl = "https://api.spotify.com/v1/search".toHttpUrl().newBuilder()
                                .addQueryParameter("q", normalized)
                                .addQueryParameter("type", "show")
                                .addQueryParameter("limit", SPOTIFY_SEARCH_MAX_LIMIT.toString())
                                .build()
                            SpotifyResponseParser.parseSearchShows(getJsonWithRetry(showUrl.toString()))
                        }.getOrDefault(emptyList())
                    }

                    val body0 = page0Def.await()
                    val body1 = page1Def.await()
                    var tracks = (
                        SpotifyResponseParser.parseSearchTracks(body0) +
                            (body1?.let { SpotifyResponseParser.parseSearchTracks(it) }.orEmpty())
                        ).distinctBy { it.id }
                    var artists = SpotifyResponseParser.parseSearchArtists(body0)
                    var albums = SpotifyResponseParser.parseSearchAlbums(body0)
                    var remotePlaylists = SpotifyResponseParser.parseSearchPlaylists(body0)

                    // If multi-word normalized query returned 0 tracks, retry with first primary keyword
                    if (tracks.isEmpty() && normalized.contains(" ")) {
                        val primaryWord = normalized.split(" ").firstOrNull { it.length >= 3 }.orEmpty()
                        if (primaryWord.isNotBlank()) {
                            runCatching {
                                val fallbackUrl = "https://api.spotify.com/v1/search".toHttpUrl().newBuilder()
                                    .addQueryParameter("q", primaryWord)
                                    .addQueryParameter("type", "track,artist,album,playlist")
                                    .addQueryParameter("limit", SPOTIFY_SEARCH_MAX_LIMIT.toString())
                                    .build()
                                val fbBody = getJsonWithRetry(fallbackUrl.toString())
                                tracks = SpotifyResponseParser.parseSearchTracks(fbBody)
                                if (artists.isEmpty()) artists = SpotifyResponseParser.parseSearchArtists(fbBody)
                                if (albums.isEmpty()) albums = SpotifyResponseParser.parseSearchAlbums(fbBody)
                                if (remotePlaylists.isEmpty()) remotePlaylists = SpotifyResponseParser.parseSearchPlaylists(fbBody)
                            }
                        }
                    }

                    val podcasts = showsDef.await()
                    AppLogger.i(
                        "SpotifyAPI",
                        "search('$normalized'): tracks=${tracks.size}, artists=${artists.size}, albums=${albums.size}, playlists=${remotePlaylists.size}, shows=${podcasts.size}"
                    )

                    OnlineResult.Success(
                        data = OnlineCatalogPage(
                            tracks = tracks,
                            artists = artists,
                            albums = albums,
                            remotePlaylists = remotePlaylists,
                            podcasts = podcasts
                        ),
                        providerName = displayName
                    )
                }
            } catch (e: Throwable) {
                AppLogger.w("SpotifyAPI", "search failed for '$normalized': ${e.message}")
                OnlineResult.Error(displayName, "Ошибка поиска в Spotify.")
            }
        }

    override suspend fun getByGenre(genre: String, limit: Int): OnlineResult<OnlineCatalogPage> =
        search(SpotifyResponseParser.normalizeSearchQuery(genre), limit)

    override suspend fun getArtistProfile(artistId: String): OnlineResult<Pair<Artist, List<Track>>> =
        withContext(Dispatchers.IO) {
            val rawId = artistId.removePrefix("spotify_artist_")
            if (rawId.isBlank()) return@withContext OnlineResult.Error(displayName, "Исполнитель не найден.")
            if (authManager.getValidAccessToken() == null) {
                return@withContext OnlineResult.Error(displayName, "Требуется вход в Spotify.")
            }
            try {
                // 1) Fetch artist metadata safely
                val artist = if (!rawId.startsWith("-") && rawId.length >= 10) {
                    runCatching {
                        SpotifyResponseParser.parseSingleArtist(
                            getJsonWithRetry("https://api.spotify.com/v1/artists/$rawId")
                        )
                    }.getOrNull()
                } else {
                    null
                } ?: throw IOException("Artist not found")

                // 2) Spotify 2026 removed /v1/artists/{id}/top-tracks in Dev Mode!
                // Fetch artist's tracks using paginated /v1/search (limit=10, offset=0 & 10) in parallel!
                val tracks = coroutineScope {
                    val page0 = async {
                        runCatching {
                            val url = "https://api.spotify.com/v1/search".toHttpUrl().newBuilder()
                                .addQueryParameter("q", artist.name)
                                .addQueryParameter("type", "track")
                                .addQueryParameter("limit", SPOTIFY_SEARCH_MAX_LIMIT.toString())
                                .addQueryParameter("offset", "0")
                                .build()
                            SpotifyResponseParser.parseSearchTracks(getJsonWithRetry(url.toString()))
                        }.getOrDefault(emptyList())
                    }
                    val page1 = async {
                        runCatching {
                            val url = "https://api.spotify.com/v1/search".toHttpUrl().newBuilder()
                                .addQueryParameter("q", artist.name)
                                .addQueryParameter("type", "track")
                                .addQueryParameter("limit", SPOTIFY_SEARCH_MAX_LIMIT.toString())
                                .addQueryParameter("offset", SPOTIFY_SEARCH_MAX_LIMIT.toString())
                                .build()
                            SpotifyResponseParser.parseSearchTracks(getJsonWithRetry(url.toString()))
                        }.getOrDefault(emptyList())
                    }
                    val combined = (page0.await() + page1.await()).distinctBy { it.id }
                    val exactMatches = combined.filter {
                        it.artistId == artist.id || it.artist.contains(artist.name, ignoreCase = true)
                    }
                    exactMatches.ifEmpty { combined }
                }

                AppLogger.i("SpotifyAPI", "getArtistProfile('${artist.name}'): tracks=${tracks.size}")
                OnlineResult.Success(artist to tracks, displayName)
            } catch (e: Throwable) {
                AppLogger.w("SpotifyAPI", "getArtistProfile failed: ${e.message}")
                OnlineResult.Error(displayName, "Не удалось загрузить профиль артиста Spotify.")
            }
        }

    private suspend fun getJsonWithRetry(url: String): String {
        val token = authManager.getValidAccessToken() ?: throw IOException("No Spotify token")
        val first = executeGet(url, token)
        if (first.first == 401) {
            val refreshed = authManager.getValidAccessToken(forceRefresh = true)
                ?: throw IOException("HTTP 401")
            val retry = executeGet(url, refreshed)
            if (retry.first !in 200..299) {
                AppLogger.w("SpotifyAPI", "HTTP ${retry.first} (after refresh) for $url")
                throw IOException("HTTP ${retry.first}")
            }
            return retry.second
        }
        if (first.first !in 200..299) {
            AppLogger.w("SpotifyAPI", "HTTP ${first.first} for $url")
            throw IOException("HTTP ${first.first}")
        }
        return first.second
    }

    private fun executeGet(url: String, token: String): Pair<Int, String> {
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .build()
        httpClient.newCall(request).execute().use { response ->
            return response.code to response.body?.string().orEmpty()
        }
    }

    companion object {
        // Spotify Web API 2026 Development Mode strict max limit for /v1/search & catalog listings
        const val SPOTIFY_SEARCH_MAX_LIMIT = 10
    }
}
