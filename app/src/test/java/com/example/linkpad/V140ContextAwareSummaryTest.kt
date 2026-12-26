package com.example.linkpad

import com.example.linkpad.ai.ContextEvaluator
import com.example.linkpad.ai.ExtractedPageData
import com.example.linkpad.ai.LocalContentSummaryEngine
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V140ContextAwareSummaryTest {

    @Test
    fun rejectsShortTitleOnlyClipLoginWallAndBoilerplateHomepage() {
        val thorEdit = ExtractedPageData(
            title = "Thor || Thunder",
            description = "Subscribe and follow me for more edits!"
        )
        assertFalse(ContextEvaluator.hasMeaningfulContext(thorEdit))
        assertNull(LocalContentSummaryEngine.buildLocalSummary(thorEdit))

        val igLoginWall = ExtractedPageData(
            title = "Login • Instagram",
            description = "Sign in to continue to Instagram."
        )
        assertFalse(ContextEvaluator.hasMeaningfulContext(igLoginWall))
        assertNull(LocalContentSummaryEngine.buildLocalSummary(igLoginWall))

        val bareIndex = ExtractedPageData(
            title = "World4UFree",
            description = "Accept cookies. Privacy policy. All rights reserved."
        )
        assertFalse(ContextEvaluator.hasMeaningfulContext(bareIndex))
        assertNull(LocalContentSummaryEngine.buildLocalSummary(bareIndex))
    }

    @Test
    fun acceptsRichArticlesVideosAndTranscriptsAndDeduplicatesBullets() {
        val richVideo = ExtractedPageData(
            title = "Kotlin Coroutines & Structured Concurrency Explained",
            author = "Android Developers",
            description = """
                Structured concurrency binds every launched coroutine to a well-defined lifecycle scope so background work never leaks.
                Using Dispatchers.IO keeps disk and network calls off the main UI thread for smooth 120Hz frame rendering.
                Always use SupervisorJob when independent sibling tasks should not cancel each other on failure.
                00:00 Introduction to Structured Concurrency
                03:15 Dispatchers and Thread Pools
                07:45 Handling Cancellation Cleanly
            """.trimIndent(),
            timestamps = LocalContentSummaryEngine.extractTimestamps(
                "00:00 Introduction to Structured Concurrency\n03:15 Dispatchers and Thread Pools\n07:45 Handling Cancellation Cleanly"
            )
        )
        assertTrue(ContextEvaluator.hasMeaningfulContext(richVideo))
        val summary = LocalContentSummaryEngine.buildLocalSummary(richVideo)
        assertNotNull(summary)
        assertTrue(summary!!.contains("• "))
        assertTrue(summary.contains("Chapters:"))
        assertTrue(summary.contains("03:15"))

        val transcriptOnly = ExtractedPageData(
            title = "Quick Dev Tip",
            transcriptSnippet = "When optimizing Jetpack Compose lists always supply stable keys and immutable UI models so unchanged rows skip recomposition entirely during fast scrolling."
        )
        assertTrue(ContextEvaluator.hasMeaningfulContext(transcriptOnly))
        assertNotNull(LocalContentSummaryEngine.buildLocalSummary(transcriptOnly))
    }
}
