package com.example.musicplayer.data.repository

import com.example.musicplayer.data.local.dao.LyricsDao
import com.example.musicplayer.data.local.entities.LyricsEntity
import com.example.musicplayer.data.remote.LyricsLookupResult
import com.example.musicplayer.data.remote.LyricsRemoteProvider
import com.example.musicplayer.data.remote.LyricsSearchCandidate
import com.example.musicplayer.data.remote.NetworkConnectivity
import com.example.musicplayer.domain.model.Track
import com.example.musicplayer.domain.model.TrackLyrics
import com.example.musicplayer.domain.usecase.LrcParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

sealed interface LyricsLoadOutcome {
    data class Available(val lyrics: TrackLyrics) : LyricsLoadOutcome
    data object Unavailable : LyricsLoadOutcome
    data class Error(val message: String) : LyricsLoadOutcome
}

/**
 * Coordinates cached Room lyrics, legal online LRCLIB lookup, manual LRC editing,
 * and manual sync offset adjustment. Never fabricates lyrics.
 */
class LyricsRepository(
    private val lyricsDao: LyricsDao,
    private val remoteProvider: LyricsRemoteProvider,
    private val networkConnectivity: NetworkConnectivity
) {
    fun observeLyrics(trackId: String): Flow<TrackLyrics?> =
        lyricsDao.observeLyrics(trackId).map { entity -> entity?.toDomain() }

    suspend fun getOrFetchLyrics(track: Track, forceRemoteRefresh: Boolean = false): LyricsLoadOutcome {
        if (track.isDemo) return LyricsLoadOutcome.Unavailable

        if (!forceRemoteRefresh) {
            lyricsDao.getByTrackId(track.id)?.let { cached ->
                return LyricsLoadOutcome.Available(cached.toDomain())
            }
        }

        if (!networkConnectivity.isOnlineNow()) {
            return LyricsLoadOutcome.Unavailable
        }

        return when (val remote = remoteProvider.fetchLyrics(track)) {
            is LyricsLookupResult.Found -> {
                val parsed = LrcParser.parse(remote.rawText)
                if (parsed.isEmpty) {
                    LyricsLoadOutcome.Unavailable
                } else {
                    val entity = LyricsEntity(
                        trackId = track.id,
                        rawLrc = remote.rawText,
                        isSynced = parsed.isSynced,
                        sourceLabel = remote.sourceLabel,
                        offsetMs = parsed.offsetMs,
                        updatedAt = System.currentTimeMillis()
                    )
                    lyricsDao.upsert(entity)
                    LyricsLoadOutcome.Available(entity.toDomain())
                }
            }
            is LyricsLookupResult.NotFound -> LyricsLoadOutcome.Unavailable
            is LyricsLookupResult.NetworkUnavailable -> LyricsLoadOutcome.Unavailable
            is LyricsLookupResult.Error -> LyricsLoadOutcome.Error(remote.userMessage)
        }
    }

    suspend fun saveManualLyrics(
        trackId: String,
        rawText: String,
        offsetMs: Long = 0L
    ): TrackLyrics? {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            lyricsDao.deleteByTrackId(trackId)
            return null
        }
        val parsed = LrcParser.parse(trimmed)
        val effectiveOffset = if (offsetMs != 0L) offsetMs else parsed.offsetMs
        val entity = LyricsEntity(
            trackId = trackId,
            rawLrc = trimmed,
            isSynced = parsed.isSynced,
            sourceLabel = if (parsed.isSynced) "Ручной LRC" else "Ручной текст",
            offsetMs = effectiveOffset,
            updatedAt = System.currentTimeMillis()
        )
        lyricsDao.upsert(entity)
        return entity.toDomain()
    }

    suspend fun updateSyncOffset(trackId: String, offsetMs: Long) {
        lyricsDao.updateOffset(trackId, offsetMs.coerceIn(-10_000L, 10_000L))
    }

    suspend fun deleteLyrics(trackId: String) {
        lyricsDao.deleteByTrackId(trackId)
    }

    suspend fun searchRemoteCandidates(query: String): List<LyricsSearchCandidate> {
        if (!networkConnectivity.isOnlineNow()) return emptyList()
        return remoteProvider.searchCandidates(query)
    }

    suspend fun applySearchCandidate(trackId: String, candidate: LyricsSearchCandidate): TrackLyrics? {
        val raw = candidate.bestRawText.trim()
        if (raw.isEmpty()) return null
        val parsed = LrcParser.parse(raw)
        val entity = LyricsEntity(
            trackId = trackId,
            rawLrc = raw,
            isSynced = parsed.isSynced,
            sourceLabel = if (parsed.isSynced) "LRCLIB (LRC)" else "LRCLIB",
            offsetMs = parsed.offsetMs,
            updatedAt = System.currentTimeMillis()
        )
        lyricsDao.upsert(entity)
        return entity.toDomain()
    }

    private fun LyricsEntity.toDomain(): TrackLyrics {
        val parsed = LrcParser.parse(rawLrc)
        return TrackLyrics(
            trackId = trackId,
            rawText = rawLrc,
            lines = parsed.lines,
            isSynced = parsed.isSynced,
            sourceLabel = sourceLabel,
            offsetMs = offsetMs,
            updatedAt = updatedAt
        )
    }
}
