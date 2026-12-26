package com.example.linkpad

import com.example.linkpad.data.local.LocalThumbnailStore
import com.example.linkpad.data.metadata.MetadataFetcher
import com.example.linkpad.data.preferences.AccentPalette
import com.example.linkpad.data.preferences.AppearanceConfig
import com.example.linkpad.data.preferences.CardStyle
import com.example.linkpad.data.preferences.CornerRoundness
import com.example.linkpad.data.preferences.GridDensity
import com.example.linkpad.data.preferences.TextSizeScale
import com.example.linkpad.data.preferences.ThemeMode
import com.example.linkpad.data.preferences.ThumbnailStyle
import com.example.linkpad.update.ApkDownloaderAndInstaller
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HdThumbAndAppearanceTest {

    @Test
    fun youtubeThumbnailCandidatesFollowStrictHdOrder() {
        val candidates = MetadataFetcher.youtubeThumbnailCandidates("dQw4w9WgXcQ")
        assertEquals(
            listOf(
                "https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg",
                "https://i.ytimg.com/vi/dQw4w9WgXcQ/sddefault.jpg",
                "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg"
            ),
            candidates
        )
    }

    @Test
    fun upgradesTwitchAndXImageUrlsAndFiltersFavicons() {
        val twitch = MetadataFetcher.upgradePlatformImageUrl(
            "https://static-cdn.jtvnw.net/previews-ttv/live_user_demo-{width}x{height}.jpg"
        )
        assertTrue(twitch.endsWith("1280x720.jpg"))

        val xSmall = MetadataFetcher.upgradePlatformImageUrl(
            "https://pbs.twimg.com/media/ABC123?format=jpg&name=small"
        )
        assertTrue(xSmall.contains("name=large"))

        val best = MetadataFetcher.pickBestImageCandidate(
            listOf(
                "https://example.com/favicon.ico",
                "https://example.com/apple-touch-icon.png",
                "https://example.com/preview-hd.jpg"
            )
        )
        assertEquals("https://example.com/preview-hd.jpg", best)
    }

    @Test
    fun appearanceConfigDefaultsAndEnumFallbacksWork() {
        val defaults = AppearanceConfig()
        assertEquals(ThemeMode.DARK, defaults.themeMode)
        assertEquals(AccentPalette.INDIGO, defaults.accentPalette)
        assertEquals(CardStyle.GLASS, defaults.cardStyle)
        assertEquals(ThumbnailStyle.WIDE_16_9, defaults.thumbnailStyle)
        assertEquals(CornerRoundness.MEDIUM, defaults.cornerRoundness)
        assertEquals(TextSizeScale.DEFAULT, defaults.textSizeScale)
        assertEquals(GridDensity.TWO_COLUMNS, defaults.gridDensity)

        assertEquals(ThemeMode.AMOLED, ThemeMode.fromKey("AMOLED"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey("unknown_mode"))
        assertEquals(AccentPalette.EMERALD, AccentPalette.fromKey("EMERALD"))
        assertEquals(CardStyle.COMPACT, CardStyle.fromKey("COMPACT"))
        assertEquals(ThumbnailStyle.TEXT_ONLY, ThumbnailStyle.fromKey("TEXT_ONLY"))
        assertEquals(3, GridDensity.fromKey("THREE_COLUMNS").columns)
    }

    @Test
    fun apkArchiveValidatorAndPkMagicBytesCheckWork() {
        assertTrue(ApkDownloaderAndInstaller.hasZipMagicBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04)))
        assertFalse(ApkDownloaderAndInstaller.hasZipMagicBytes("<!DOCTYPE html>".toByteArray()))

        assertNull(
            ApkDownloaderAndInstaller.validateArchive(
                archivePackageName = "com.example.linkpad",
                archiveVersionCode = 6L,
                currentPackageName = "com.example.linkpad",
                currentVersionCode = 5L
            )
        )
        assertNotNull(
            ApkDownloaderAndInstaller.validateArchive(
                archivePackageName = "com.example.linkpad",
                archiveVersionCode = 5L,
                currentPackageName = "com.example.linkpad",
                currentVersionCode = 5L
            )
        )
        assertNotNull(
            ApkDownloaderAndInstaller.validateArchive(
                archivePackageName = "com.other.app",
                archiveVersionCode = 99L,
                currentPackageName = "com.example.linkpad",
                currentVersionCode = 5L
            )
        )
    }

    @Test
    fun rejectsLowResThumbnailDimensionsAndFaviconOnlyCandidates() {
        assertFalse(LocalThumbnailStore.isValidThumbnailDimensions(0, 0))
        assertFalse(LocalThumbnailStore.isValidThumbnailDimensions(32, 32))
        assertFalse(LocalThumbnailStore.isValidThumbnailDimensions(64, 64))
        assertFalse(LocalThumbnailStore.isValidThumbnailDimensions(239, 140))
        assertFalse(LocalThumbnailStore.isValidThumbnailDimensions(240, 139))
        assertTrue(LocalThumbnailStore.isValidThumbnailDimensions(240, 140))
        assertTrue(LocalThumbnailStore.isValidThumbnailDimensions(1280, 720))

        assertNull(
            MetadataFetcher.pickBestImageCandidate(
                listOf(
                    "https://example.com/favicon.ico",
                    "https://example.com/apple-touch-icon-180x180.png",
                    "https://example.com/icon-64x64.png"
                )
            )
        )
    }
}
