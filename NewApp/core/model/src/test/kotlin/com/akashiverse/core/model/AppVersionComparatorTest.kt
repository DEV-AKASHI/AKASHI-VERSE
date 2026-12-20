package com.akashiverse.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionComparatorTest {

    @Test
    fun `compares semantic versions with v prefix and prereleases accurately`() {
        assertTrue(AppVersionComparator.isNewer("v0.2.0", "0.1.0"))
        assertTrue(AppVersionComparator.isNewer("1.0.0", "0.9.9"))
        assertTrue(AppVersionComparator.isNewer("0.2.0", "0.2.0-beta.1"))
        assertFalse(AppVersionComparator.isNewer("0.1.0", "0.1.0"))
        assertFalse(AppVersionComparator.isNewer("v0.1.0", "0.2.0"))
        assertFalse(AppVersionComparator.isNewer("0.2.0-beta.1", "0.2.0"))
    }

    @Test
    fun `selects matching mobile or tv apk and never crosses variants`() {
        val assets = listOf(
            ReleaseAssetCandidate("haven-mobile-v0.2.0-release.apk", "https://github.com/SCARLXRD-1/AKASHI-VERSE/releases/download/v0.2.0/haven-mobile-v0.2.0-release.apk", 25_000_000),
            ReleaseAssetCandidate("haven-mobile-v0.2.0-debug.apk", "https://github.com/SCARLXRD-1/AKASHI-VERSE/releases/download/v0.2.0/haven-mobile-v0.2.0-debug.apk", 26_000_000),
            ReleaseAssetCandidate("haven-tv-v0.2.0-release.apk", "https://github.com/SCARLXRD-1/AKASHI-VERSE/releases/download/v0.2.0/haven-tv-v0.2.0-release.apk", 25_500_000),
            ReleaseAssetCandidate("SHA256SUMS.txt", "https://github.com/SCARLXRD-1/AKASHI-VERSE/releases/download/v0.2.0/SHA256SUMS.txt", 256),
        )

        assertEquals(
            "haven-mobile-v0.2.0-release.apk",
            AppVersionComparator.selectReleaseAsset(assets, HavenAppVariant.MOBILE, preferDebug = false)?.name,
        )
        assertEquals(
            "haven-mobile-v0.2.0-debug.apk",
            AppVersionComparator.selectReleaseAsset(assets, HavenAppVariant.MOBILE, preferDebug = true)?.name,
        )
        assertEquals(
            "haven-tv-v0.2.0-release.apk",
            AppVersionComparator.selectReleaseAsset(assets, HavenAppVariant.TV, preferDebug = false)?.name,
        )
        assertEquals("SHA256SUMS.txt", AppVersionComparator.selectChecksumAsset(assets)?.name)
    }

    @Test
    fun `rejects non-github download hosts and parses SHA256SUMS lines`() {
        assertTrue(AppVersionComparator.isAllowedDownloadUrl("https://github.com/SCARLXRD-1/AKASHI-VERSE/releases/download/v0.2.0/app.apk"))
        assertTrue(AppVersionComparator.isAllowedDownloadUrl("https://objects.githubusercontent.com/github-production-release-asset/app.apk"))
        assertFalse(AppVersionComparator.isAllowedDownloadUrl("http://github.com/SCARLXRD-1/AKASHI-VERSE/app.apk"))
        assertFalse(AppVersionComparator.isAllowedDownloadUrl("https://evil.example.com/haven-mobile.apk"))

        val mobileHash = "a".repeat(64)
        val tvHash = "b".repeat(64)
        val sums = """
            $mobileHash  haven-mobile-v0.2.0-release.apk
            $tvHash *haven-tv-v0.2.0-release.apk
        """.trimIndent()
        assertEquals(mobileHash, AppVersionComparator.parseSha256ForAsset(sums, "haven-mobile-v0.2.0-release.apk"))
        assertEquals(tvHash, AppVersionComparator.parseSha256ForAsset(sums, "haven-tv-v0.2.0-release.apk"))
        assertNull(AppVersionComparator.parseSha256ForAsset(sums, "other.apk"))
    }
}
