package com.example.linkpad

import com.example.linkpad.data.metadata.Platform
import com.example.linkpad.data.metadata.PlatformDetector
import org.junit.Assert.assertEquals
import org.junit.Test

class PlatformDetectorTest {

    @Test
    fun detectsKnownPlatformsAndSubdomains() {
        assertEquals(Platform.INSTAGRAM, PlatformDetector.detect("https://www.instagram.com/reel/abc/"))
        assertEquals(Platform.INSTAGRAM, PlatformDetector.detect("https://instagr.am/p/xyz"))
        assertEquals(Platform.YOUTUBE, PlatformDetector.detect("https://m.youtube.com/watch?v=123"))
        assertEquals(Platform.YOUTUBE, PlatformDetector.detect("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals(Platform.DISCORD, PlatformDetector.detect("https://discord.gg/android"))
        assertEquals(Platform.DISCORD, PlatformDetector.detect("https://discord.com/channels/1/2"))
        assertEquals(Platform.TWITCH, PlatformDetector.detect("https://clips.twitch.tv/ClipName"))
        assertEquals(Platform.TIKTOK, PlatformDetector.detect("https://vm.tiktok.com/ZM12345/"))
        assertEquals(Platform.X, PlatformDetector.detect("https://x.com/androiddev/status/1"))
        assertEquals(Platform.X, PlatformDetector.detect("https://twitter.com/kotlin"))
        assertEquals(Platform.REDDIT, PlatformDetector.detect("https://old.reddit.com/r/androiddev"))
        assertEquals(Platform.WEB, PlatformDetector.detect("https://developer.android.com/compose"))
    }

    @Test
    fun returnsHostAsFallbackTitleForGenericWebLinks() {
        assertEquals("developer.android.com", PlatformDetector.fallbackTitle("https://developer.android.com/compose"))
        assertEquals("Instagram Post", PlatformDetector.fallbackTitle("https://www.instagram.com/p/123/"))
    }
}
