package com.example.musicplayer.data.remote

import com.example.musicplayer.domain.model.MusicMood
import kotlin.math.abs

data class RightsEvaluation(
    val isAllowedInCatalog: Boolean,
    val isStreamable: Boolean,
    val isDownloadable: Boolean,
    val licenseName: String,
    val licenseUrl: String? = null
)

/**
 * Strict legal rights and licensing verifier for online music providers.
 * Ensures gated, non-streamable, or unclear-license items never enter the catalog
 * and never display false download availability.
 */
object LicenseValidator {

    private val ALLOWED_OPEN_LICENSE_URLS = listOf(
        "creativecommons.org/licenses/",
        "creativecommons.org/publicdomain/"
    )

    private val ALLOWED_OPEN_LICENSE_TOKENS = listOf(
        "cc0",
        "cc-by",
        "cc by",
        "creative commons",
        "public domain",
        "publicdomain"
    )

    private val FORBIDDEN_RIGHTS_TOKENS = listOf(
        "all rights reserved",
        "copyrighted",
        "in copyright",
        "not for redistribution",
        "restricted"
    )

    private val ACCENT_PALETTE = listOf(
        0xFF1ED760L to 0xFF0E3820L,
        0xFF00BFA5L to 0xFF0D2E2AL,
        0xFF1E88E5L to 0xFF0D2340L,
        0xFF8E24AAL to 0xFF281034L,
        0xFFFF6D00L to 0xFF3A1B08L,
        0xFFE91E63L to 0xFF3A0F20L,
        0xFF3949ABL to 0xFF141A3EL,
        0xFF26A69AL to 0xFF102A28L
    )

    fun evaluateAudiusRights(
        isStreamable: Boolean,
        isDownloadable: Boolean,
        isStreamGated: Boolean,
        hasStreamConditions: Boolean,
        isDownloadGated: Boolean,
        hasDownloadConditions: Boolean,
        isDeleted: Boolean,
        isUnlisted: Boolean,
        durationSec: Int
    ): RightsEvaluation {
        if (isDeleted || isUnlisted || durationSec < 5) {
            return RightsEvaluation(false, false, false, "")
        }

        val canStream = isStreamable && !isStreamGated && !hasStreamConditions
        if (!canStream) {
            return RightsEvaluation(false, false, false, "")
        }

        val canDownload = isDownloadable && !isDownloadGated && !hasDownloadConditions
        val license = if (canDownload) "Audius Open Stream & Download" else "Audius Stream Only"

        return RightsEvaluation(
            isAllowedInCatalog = true,
            isStreamable = true,
            isDownloadable = canDownload,
            licenseName = license,
            licenseUrl = "https://audius.co/legal/terms-of-use"
        )
    }

    /**
     * Strict whitelist for Internet Archive audio: rejects any material with missing,
     * ambiguous, or restricted rights.
     */
    fun evaluateInternetArchiveRights(
        licenseUrl: String?,
        rightsText: String?
    ): RightsEvaluation {
        val rawUrl = licenseUrl?.trim().orEmpty()
        val rawRights = rightsText?.trim().orEmpty()
        val combined = "$rawUrl $rawRights".lowercase()

        if (combined.isBlank()) {
            return RightsEvaluation(false, false, false, "")
        }

        if (FORBIDDEN_RIGHTS_TOKENS.any { combined.contains(it) }) {
            return RightsEvaluation(false, false, false, "")
        }

        val hasVerifiedUrl = ALLOWED_OPEN_LICENSE_URLS.any { rawUrl.lowercase().contains(it) }
        val hasVerifiedToken = ALLOWED_OPEN_LICENSE_TOKENS.any { combined.contains(it) }

        if (!hasVerifiedUrl && !hasVerifiedToken) {
            return RightsEvaluation(false, false, false, "")
        }

        val label = formatLicenseLabel(rawUrl, rawRights)
        val validUrl = rawUrl.takeIf { it.startsWith("http://") || it.startsWith("https://") }

        return RightsEvaluation(
            isAllowedInCatalog = true,
            isStreamable = true,
            isDownloadable = true,
            licenseName = label,
            licenseUrl = validUrl
        )
    }

    fun evaluateJamendoRights(
        streamUrl: String?,
        downloadUrl: String?,
        audioDownloadAllowed: Boolean,
        licenseCcUrl: String?
    ): RightsEvaluation {
        if (streamUrl.isNullOrBlank()) {
            return RightsEvaluation(false, false, false, "")
        }
        val cleanLicenseUrl = licenseCcUrl?.trim().orEmpty()
        val hasValidCc = ALLOWED_OPEN_LICENSE_URLS.any { cleanLicenseUrl.lowercase().contains(it) }
        val canDownload = audioDownloadAllowed && !downloadUrl.isNullOrBlank() && hasValidCc

        return RightsEvaluation(
            isAllowedInCatalog = true,
            isStreamable = true,
            isDownloadable = canDownload,
            licenseName = if (hasValidCc) formatLicenseLabel(cleanLicenseUrl, "") else "Jamendo Stream License",
            licenseUrl = cleanLicenseUrl.takeIf { it.startsWith("http") }
        )
    }

    fun formatLicenseLabel(licenseUrl: String, rightsText: String): String {
        val lower = "$licenseUrl $rightsText".lowercase()
        return when {
            lower.contains("publicdomain/zero") || lower.contains("cc0") -> "CC0 Public Domain"
            lower.contains("publicdomain/mark") || lower.contains("public domain") -> "Public Domain"
            lower.contains("by-nc-nd") -> "CC BY-NC-ND"
            lower.contains("by-nc-sa") -> "CC BY-NC-SA"
            lower.contains("by-nc") -> "CC BY-NC"
            lower.contains("by-nd") -> "CC BY-ND"
            lower.contains("by-sa") -> "CC BY-SA"
            lower.contains("/by/") || lower.contains("cc-by") || lower.contains("cc by") -> "CC BY"
            else -> "Creative Commons"
        }
    }

    fun accentPairForKey(key: String): Pair<Long, Long> {
        val idx = abs(key.hashCode()) % ACCENT_PALETTE.size
        return ACCENT_PALETTE[idx]
    }

    fun estimateAudioProfile(genre: String, moodHint: String? = null): Triple<MusicMood, Float, Float> {
        val g = "${genre.lowercase()} ${moodHint.orEmpty().lowercase()}"
        return when {
            g.contains("workout") || g.contains("metal") || g.contains("rock") || g.contains("drum") ->
                Triple(MusicMood.WORKOUT, 132f, 0.88f)
            g.contains("electronic") || g.contains("house") || g.contains("techno") || g.contains("edm") || g.contains("energ") ->
                Triple(MusicMood.ENERGETIC, 126f, 0.85f)
            g.contains("rap") || g.contains("hip") || g.contains("trap") ->
                Triple(MusicMood.WORKOUT, 118f, 0.78f)
            g.contains("classic") || g.contains("ambient") || g.contains("focus") || g.contains("instrumental") || g.contains("soundtrack") ->
                Triple(MusicMood.FOCUS, 84f, 0.36f)
            g.contains("sad") || g.contains("melanch") || g.contains("blues") ->
                Triple(MusicMood.SAD, 82f, 0.38f)
            g.contains("happy") || g.contains("pop") || g.contains("funk") || g.contains("disco") ->
                Triple(MusicMood.HAPPY, 118f, 0.76f)
            else ->
                Triple(MusicMood.CHILL, 102f, 0.56f)
        }
    }
}
