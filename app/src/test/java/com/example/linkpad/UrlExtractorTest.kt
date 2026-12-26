package com.example.linkpad

import com.example.linkpad.data.metadata.UrlExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlExtractorTest {

    @Test
    fun extractsUrlFromNoisyShareText() {
        val raw = "Check out this reel! https://www.instagram.com/reel/Cx12345/?igsh=abc. So cool!"
        assertEquals(
            "https://www.instagram.com/reel/Cx12345/?igsh=abc",
            UrlExtractor.extractFirstUrl(raw)
        )
    }

    @Test
    fun extractsBareDomainsAndMultilineCaptionsWithEmojisAndHashtags() {
        val igCaption = "🔥 Must watch lighting setup!\n\ninstagram.com/reel/DAbCdEf123/?igsh=xyz\n\n#reels #lighting"
        assertEquals(
            "https://instagram.com/reel/DAbCdEf123/?igsh=xyz",
            UrlExtractor.extractFirstUrl(igCaption)
        )

        val ytCaption = "Great video by dev 👇\nyoutu.be/dQw4w9WgXcQ?si=abc123\n#android #compose"
        assertEquals(
            "https://youtu.be/dQw4w9WgXcQ?si=abc123",
            UrlExtractor.extractFirstUrl(ytCaption)
        )

        assertEquals(
            "https://x.com/androiddev/status/12345",
            UrlExtractor.extractFirstUrl("Saw this thread: x.com/androiddev/status/12345!")
        )
    }

    @Test
    fun keepsBalancedParenthesesInWikipediaUrl() {
        val raw = "Read https://en.wikipedia.org/wiki/Kotlin_(programming_language) today."
        assertEquals(
            "https://en.wikipedia.org/wiki/Kotlin_(programming_language)",
            UrlExtractor.extractFirstUrl(raw)
        )
    }

    @Test
    fun normalizesManualInputWithoutScheme() {
        assertEquals(
            "https://youtu.be/dQw4w9WgXcQ",
            UrlExtractor.normalizeUserInput("youtu.be/dQw4w9WgXcQ")
        )
    }

    @Test
    fun returnsNullWhenNoValidUrlExists() {
        assertNull(UrlExtractor.extractFirstUrl("Just some plain text without links"))
        assertNull(UrlExtractor.extractFirstUrl(""))
        assertNull(UrlExtractor.extractFirstUrl(null))
    }
}
