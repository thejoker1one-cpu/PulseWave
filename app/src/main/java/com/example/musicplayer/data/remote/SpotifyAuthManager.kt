package com.example.musicplayer.data.remote

import com.example.musicplayer.domain.model.SpotifyUserProfile
import com.example.musicplayer.utils.AppLogger
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

data class SpotifySessionSnapshot(
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresAtMs: Long = 0L,
    val userDisplayName: String? = null,
    val pendingCodeVerifier: String? = null,
    val pendingState: String? = null,
    val userId: String? = null,
    val userEmail: String? = null,
    val userCountry: String? = null,
    val userProduct: String? = null,
    val userAvatarUrl: String? = null,
    val userFollowersCount: Int = 0
) {
    val isConnected: Boolean
        get() = !accessToken.isNullOrBlank() || !refreshToken.isNullOrBlank()

    fun toUserProfile(): SpotifyUserProfile? {
        if (!isConnected && userDisplayName.isNullOrBlank() && userId.isNullOrBlank()) return null
        return SpotifyUserProfile(
            id = userId.orEmpty(),
            displayName = userDisplayName ?: "Spotify",
            email = userEmail,
            country = userCountry,
            product = userProduct,
            avatarUrl = userAvatarUrl,
            followersCount = userFollowersCount
        )
    }
}

interface SpotifyTokenPersistence {
    suspend fun loadSpotifySession(): SpotifySessionSnapshot
    suspend fun saveSpotifySession(snapshot: SpotifySessionSnapshot)
    suspend fun clearSpotifySession()
}

object NoOpSpotifyTokenPersistence : SpotifyTokenPersistence {
    override suspend fun loadSpotifySession(): SpotifySessionSnapshot = SpotifySessionSnapshot()
    override suspend fun saveSpotifySession(snapshot: SpotifySessionSnapshot) = Unit
    override suspend fun clearSpotifySession() = Unit
}

data class SpotifyAuthUiState(
    val isClientConfigured: Boolean = false,
    val isConnected: Boolean = false,
    val isAuthenticating: Boolean = false,
    val userDisplayName: String? = null,
    val userProfile: SpotifyUserProfile? = null,
    val lastError: String? = null
)

/**
 * Official Spotify OAuth 2.0 PKCE Authentication Manager (no client secret needed on mobile).
 * Handles authorization URL generation, deep-link `pulsewave://callback` code exchange,
 * automatic refresh-token renewal, profile hydration, and secure local session persistence.
 */
class SpotifyAuthManager(
    private val httpClient: OkHttpClient,
    private val clientIdProvider: () -> String?,
    private val persistence: SpotifyTokenPersistence = NoOpSpotifyTokenPersistence,
    private val nowMsProvider: () -> Long = { System.currentTimeMillis() }
) {
    private val _authState = MutableStateFlow(
        SpotifyAuthUiState(isClientConfigured = !clientIdProvider().isNullOrBlank())
    )
    val authState: StateFlow<SpotifyAuthUiState> = _authState.asStateFlow()

    @Volatile
    private var currentSession: SpotifySessionSnapshot = SpotifySessionSnapshot()

    val isClientConfigured: Boolean
        get() = !clientIdProvider().isNullOrBlank()

    val isConnected: Boolean
        get() = currentSession.isConnected

    suspend fun restoreSession() = withContext(Dispatchers.IO) {
        val saved = runCatching { persistence.loadSpotifySession() }.getOrDefault(SpotifySessionSnapshot())
        currentSession = saved
        _authState.value = SpotifyAuthUiState(
            isClientConfigured = isClientConfigured,
            isConnected = saved.isConnected,
            userDisplayName = saved.userDisplayName,
            userProfile = saved.toUserProfile()
        )
        AppLogger.i("SpotifyAuth", "Session restored: connected=${saved.isConnected}")
    }

    suspend fun refreshUserProfile(): SpotifyUserProfile? = withContext(Dispatchers.IO) {
        val token = getValidAccessToken() ?: return@withContext currentSession.toUserProfile()
        val profile = fetchUserProfile(token) ?: return@withContext currentSession.toUserProfile()
        val updated = currentSession.copy(
            userDisplayName = profile.displayName,
            userId = profile.id.ifBlank { currentSession.userId },
            userEmail = profile.email ?: currentSession.userEmail,
            userCountry = profile.country ?: currentSession.userCountry,
            userProduct = profile.product ?: currentSession.userProduct,
            userAvatarUrl = profile.avatarUrl ?: currentSession.userAvatarUrl,
            userFollowersCount = profile.followersCount
        )
        currentSession = updated
        persistence.saveSpotifySession(updated)
        _authState.value = _authState.value.copy(
            userDisplayName = profile.displayName,
            userProfile = profile
        )
        profile
    }

    /**
     * Generates a fresh PKCE code verifier/challenge and returns the official Spotify
     * authorization URL to open in the user's browser.
     */
    suspend fun buildAuthorizationUrl(): String? = withContext(Dispatchers.IO) {
        val clientId = clientIdProvider()?.trim()?.takeIf { it.isNotBlank() } ?: return@withContext null
        val verifier = generateCodeVerifier()
        val challenge = generateCodeChallenge(verifier)
        val state = generateRandomState()

        val updated = currentSession.copy(
            pendingCodeVerifier = verifier,
            pendingState = state
        )
        currentSession = updated
        persistence.saveSpotifySession(updated)

        _authState.value = _authState.value.copy(isAuthenticating = true, lastError = null)
        AppLogger.i("SpotifyAuth", "Starting PKCE authorization flow")

        "https://accounts.spotify.com/authorize".toHttpUrl().newBuilder()
            .addQueryParameter("client_id", clientId)
            .addQueryParameter("response_type", "code")
            .addQueryParameter("redirect_uri", REDIRECT_URI)
            .addQueryParameter("code_challenge_method", "S256")
            .addQueryParameter("code_challenge", challenge)
            .addQueryParameter("state", state)
            .addQueryParameter("scope", SCOPES)
            .build()
            .toString()
    }

    /**
     * Handles the `pulsewave://callback?code=...&state=...` redirect from Spotify OAuth.
     */
    suspend fun handleAuthCallback(callbackUriString: String): Result<String> = withContext(Dispatchers.IO) {
        val parsed = runCatching { callbackUriString.replaceFirst("pulsewave://", "https://").toHttpUrl() }.getOrNull()
            ?: return@withContext Result.failure(IllegalArgumentException("Некорректный callback URI."))

        val errorParam = parsed.queryParameter("error")
        if (!errorParam.isNullOrBlank()) {
            _authState.value = _authState.value.copy(
                isAuthenticating = false,
                lastError = "Авторизация Spotify отменена ($errorParam)."
            )
            AppLogger.w("SpotifyAuth", "Authorization declined: $errorParam")
            return@withContext Result.failure(IllegalStateException(errorParam))
        }

        val code = parsed.queryParameter("code")
        val returnedState = parsed.queryParameter("state")
        if (code.isNullOrBlank()) {
            _authState.value = _authState.value.copy(isAuthenticating = false)
            return@withContext Result.failure(IllegalArgumentException("Код авторизации отсутствует."))
        }

        val saved = if (currentSession.pendingCodeVerifier.isNullOrBlank()) {
            persistence.loadSpotifySession()
        } else {
            currentSession
        }
        val verifier = saved.pendingCodeVerifier
        if (verifier.isNullOrBlank()) {
            _authState.value = _authState.value.copy(
                isAuthenticating = false,
                lastError = "Сессия входа истекла. Нажмите «Подключить Spotify» ещё раз."
            )
            return@withContext Result.failure(IllegalStateException("Missing PKCE verifier"))
        }
        if (!saved.pendingState.isNullOrBlank() && returnedState != saved.pendingState) {
            _authState.value = _authState.value.copy(
                isAuthenticating = false,
                lastError = "Несовпадение параметра state при входе в Spotify."
            )
            return@withContext Result.failure(SecurityException("State mismatch"))
        }

        val clientId = clientIdProvider()?.trim()?.takeIf { it.isNotBlank() }
            ?: return@withContext Result.failure(IllegalStateException("SPOTIFY_CLIENT_ID missing"))

        val form = FormBody.Builder()
            .add("client_id", clientId)
            .add("grant_type", "authorization_code")
            .add("code", code)
            .add("redirect_uri", REDIRECT_URI)
            .add("code_verifier", verifier)
            .build()

        val request = Request.Builder()
            .url("https://accounts.spotify.com/api/token")
            .post(form)
            .header("Accept", "application/json")
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Spotify token error HTTP ${response.code}")
                }
                val obj = JsonParser.parseString(body).asJsonObject
                val accessToken = obj.get("access_token")?.asString
                    ?: throw IllegalStateException("Missing access_token")
                val refreshToken = obj.get("refresh_token")?.asString ?: saved.refreshToken
                val expiresIn = obj.get("expires_in")?.asLong ?: 3600L
                val expiresAt = nowMsProvider() + expiresIn * 1000L

                val profile = fetchUserProfile(accessToken)
                val displayName = profile?.displayName ?: "Spotify Premium"
                val newSession = SpotifySessionSnapshot(
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    expiresAtMs = expiresAt,
                    userDisplayName = displayName,
                    pendingCodeVerifier = null,
                    pendingState = null,
                    userId = profile?.id,
                    userEmail = profile?.email,
                    userCountry = profile?.country,
                    userProduct = profile?.product,
                    userAvatarUrl = profile?.avatarUrl,
                    userFollowersCount = profile?.followersCount ?: 0
                )
                currentSession = newSession
                persistence.saveSpotifySession(newSession)
                _authState.value = SpotifyAuthUiState(
                    isClientConfigured = true,
                    isConnected = true,
                    isAuthenticating = false,
                    userDisplayName = displayName,
                    userProfile = newSession.toUserProfile(),
                    lastError = null
                )
                AppLogger.i("SpotifyAuth", "Connected Spotify account: $displayName (${profile?.product ?: "unknown"})")
                displayName
            }
        }.onFailure { err ->
            AppLogger.e("SpotifyAuth", "Token exchange failed: ${err.message}", err)
            _authState.value = _authState.value.copy(
                isAuthenticating = false,
                lastError = "Не удалось завершить вход в Spotify: ${err.message ?: "ошибка сети"}."
            )
        }
    }

    /**
     * Returns a valid Spotify access token, automatically refreshing it if expired or [forceRefresh] is true.
     */
    suspend fun getValidAccessToken(forceRefresh: Boolean = false): String? = withContext(Dispatchers.IO) {
        if (!currentSession.isConnected) {
            currentSession = runCatching { persistence.loadSpotifySession() }.getOrDefault(SpotifySessionSnapshot())
        }
        val session = currentSession
        val token = session.accessToken
        if (!forceRefresh && !token.isNullOrBlank() && nowMsProvider() < session.expiresAtMs - 60_000L) {
            return@withContext token
        }
        val refreshToken = session.refreshToken?.takeIf { it.isNotBlank() } ?: return@withContext null
        val clientId = clientIdProvider()?.trim()?.takeIf { it.isNotBlank() } ?: return@withContext null

        val form = FormBody.Builder()
            .add("client_id", clientId)
            .add("grant_type", "refresh_token")
            .add("refresh_token", refreshToken)
            .build()

        val request = Request.Builder()
            .url("https://accounts.spotify.com/api/token")
            .post(form)
            .header("Accept", "application/json")
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    AppLogger.w("SpotifyAuth", "Token refresh failed HTTP ${response.code}")
                    return@use null
                }
                val body = response.body?.string().orEmpty()
                val obj = JsonParser.parseString(body).asJsonObject
                val newAccess = obj.get("access_token")?.asString ?: return@use null
                val newRefresh = obj.get("refresh_token")?.asString ?: refreshToken
                val expiresIn = obj.get("expires_in")?.asLong ?: 3600L
                val refreshed = session.copy(
                    accessToken = newAccess,
                    refreshToken = newRefresh,
                    expiresAtMs = nowMsProvider() + expiresIn * 1000L
                )
                currentSession = refreshed
                persistence.saveSpotifySession(refreshed)
                _authState.value = _authState.value.copy(isConnected = true)
                AppLogger.d("SpotifyAuth", "Access token refreshed successfully")
                newAccess
            }
        }.getOrNull()
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        currentSession = SpotifySessionSnapshot()
        persistence.clearSpotifySession()
        _authState.value = SpotifyAuthUiState(
            isClientConfigured = isClientConfigured,
            isConnected = false,
            userDisplayName = null,
            userProfile = null
        )
        AppLogger.i("SpotifyAuth", "Disconnected Spotify account")
    }

    private fun fetchUserProfile(accessToken: String): SpotifyUserProfile? {
        return runCatching {
            val req = Request.Builder()
                .url("https://api.spotify.com/v1/me")
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                parseUserProfile(resp.body?.string().orEmpty())
            }
        }.getOrNull()
    }

    companion object {
        const val REDIRECT_URI = "pulsewave://callback"
        const val SCOPES = "user-read-private user-read-email user-top-read user-library-read user-library-modify " +
            "user-follow-read user-read-recently-played playlist-read-private " +
            "user-read-playback-state user-modify-playback-state user-read-currently-playing"

        fun parseUserProfile(json: String): SpotifyUserProfile? {
            val obj = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return null
            val id = obj.get("id")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
            val displayName = obj.get("display_name")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
                ?: id.ifBlank { return null }
            val email = obj.get("email")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
            val country = obj.get("country")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
            val product = obj.get("product")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
            val avatarUrl = obj.getAsJsonArray("images")
                ?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("url")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
            val followers = obj.getAsJsonObject("followers")
                ?.get("total")?.takeIf { !it.isJsonNull }?.let { runCatching { it.asInt }.getOrDefault(0) } ?: 0

            return SpotifyUserProfile(
                id = id,
                displayName = displayName,
                email = email,
                country = country,
                product = product,
                avatarUrl = avatarUrl,
                followersCount = followers
            )
        }

        fun generateCodeVerifier(): String {
            val bytes = ByteArray(64)
            SecureRandom().nextBytes(bytes)
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }

        fun generateCodeChallenge(verifier: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
        }

        private fun generateRandomState(): String {
            val bytes = ByteArray(16)
            SecureRandom().nextBytes(bytes)
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }
    }
}
