package com.example.musicplayer.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LicenseValidatorTest {

    @Test
    fun audius_checksStreamableDownloadableAndAccessGatingStrictly() {
        val openBoth = LicenseValidator.evaluateAudiusRights(
            isStreamable = true,
            isDownloadable = true,
            isStreamGated = false,
            hasStreamConditions = false,
            isDownloadGated = false,
            hasDownloadConditions = false,
            isDeleted = false,
            isUnlisted = false,
            durationSec = 180
        )
        assertTrue(openBoth.isAllowedInCatalog)
        assertTrue(openBoth.isStreamable)
        assertTrue(openBoth.isDownloadable)

        val streamOnly = LicenseValidator.evaluateAudiusRights(
            isStreamable = true,
            isDownloadable = false,
            isStreamGated = false,
            hasStreamConditions = false,
            isDownloadGated = false,
            hasDownloadConditions = false,
            isDeleted = false,
            isUnlisted = false,
            durationSec = 180
        )
        assertTrue(streamOnly.isAllowedInCatalog)
        assertTrue(streamOnly.isStreamable)
        assertFalse(streamOnly.isDownloadable)

        // Download-gated track must NOT be downloadable even if is_downloadable=true
        val downloadGated = LicenseValidator.evaluateAudiusRights(
            isStreamable = true,
            isDownloadable = true,
            isStreamGated = false,
            hasStreamConditions = false,
            isDownloadGated = true,
            hasDownloadConditions = true,
            isDeleted = false,
            isUnlisted = false,
            durationSec = 180
        )
        assertTrue(downloadGated.isAllowedInCatalog)
        assertFalse(downloadGated.isDownloadable)

        // Stream-gated / paywalled track must be excluded completely
        val streamGated = LicenseValidator.evaluateAudiusRights(
            isStreamable = true,
            isDownloadable = true,
            isStreamGated = true,
            hasStreamConditions = true,
            isDownloadGated = false,
            hasDownloadConditions = false,
            isDeleted = false,
            isUnlisted = false,
            durationSec = 180
        )
        assertFalse(streamGated.isAllowedInCatalog)
    }

    @Test
    fun internetArchive_acceptsVerifiedCreativeCommonsAndRejectsUnclearRights() {
        val ccBy = LicenseValidator.evaluateInternetArchiveRights(
            licenseUrl = "https://creativecommons.org/licenses/by/4.0/",
            rightsText = null
        )
        assertTrue(ccBy.isAllowedInCatalog)
        assertTrue(ccBy.isDownloadable)
        assertEquals("CC BY", ccBy.licenseName)

        val publicDomain = LicenseValidator.evaluateInternetArchiveRights(
            licenseUrl = "https://creativecommons.org/publicdomain/zero/1.0/",
            rightsText = null
        )
        assertTrue(publicDomain.isAllowedInCatalog)
        assertEquals("CC0 Public Domain", publicDomain.licenseName)

        // Blank, unclear, or restricted rights MUST be rejected
        assertFalse(LicenseValidator.evaluateInternetArchiveRights(null, null).isAllowedInCatalog)
        assertFalse(LicenseValidator.evaluateInternetArchiveRights("", "Unknown usage terms").isAllowedInCatalog)
        assertFalse(
            LicenseValidator.evaluateInternetArchiveRights(
                licenseUrl = "https://creativecommons.org/licenses/by/4.0/",
                rightsText = "All rights reserved by label"
            ).isAllowedInCatalog
        )
    }

    @Test
    fun jamendo_respectsAudioDownloadAllowedAndCcLicense() {
        val allowed = LicenseValidator.evaluateJamendoRights(
            streamUrl = "https://mp3d.jamendo.com/track/1",
            downloadUrl = "https://mp3d.jamendo.com/download/track/1",
            audioDownloadAllowed = true,
            licenseCcUrl = "https://creativecommons.org/licenses/by-nc-sa/3.0/"
        )
        assertTrue(allowed.isAllowedInCatalog)
        assertTrue(allowed.isDownloadable)
        assertEquals("CC BY-NC-SA", allowed.licenseName)

        val streamOnly = LicenseValidator.evaluateJamendoRights(
            streamUrl = "https://mp3d.jamendo.com/track/2",
            downloadUrl = "https://mp3d.jamendo.com/download/track/2",
            audioDownloadAllowed = false,
            licenseCcUrl = "https://creativecommons.org/licenses/by/4.0/"
        )
        assertTrue(streamOnly.isAllowedInCatalog)
        assertFalse(streamOnly.isDownloadable)

        val broken = LicenseValidator.evaluateJamendoRights(
            streamUrl = "",
            downloadUrl = null,
            audioDownloadAllowed = false,
            licenseCcUrl = null
        )
        assertFalse(broken.isAllowedInCatalog)
    }
}
